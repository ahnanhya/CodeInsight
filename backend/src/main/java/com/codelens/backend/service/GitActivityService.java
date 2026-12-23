package com.codelens.backend.service;

import com.codelens.backend.entity.GitCommitActivity;
import com.codelens.backend.repository.GitCommitActivityRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.*;

@Service
public class GitActivityService {

    private static final Logger LOGGER = LoggerFactory.getLogger(GitActivityService.class);

    private final GitCommitActivityRepository repository;
    private final GitHubService github;
    private final JavaCodeAnalyzer analyzer;
    private final ObjectMapper mapper;
    private final String webhookSecret;

    public GitActivityService(GitCommitActivityRepository repository, GitHubService github, JavaCodeAnalyzer analyzer, ObjectMapper mapper, @Value("${github.webhook.secret:}") String webhookSecret) {
        this.repository = repository;
        this.github = github;
        this.analyzer = analyzer;
        this.mapper = mapper;
        this.webhookSecret = webhookSecret == null ? "" : webhookSecret;
    }

    public boolean validSignature(String raw, String signature) {
        if (webhookSecret.isBlank()) {
            return false;

        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(webhookSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] digest = mac.doFinal(raw.getBytes(StandardCharsets.UTF_8));
            StringBuilder expected = new StringBuilder("sha256=");
            for (byte b : digest) {
                expected.append(String.format("%02x", b));

            }
            return signature != null && MessageDigest.isEqual(expected.toString().getBytes(StandardCharsets.UTF_8), signature.getBytes(StandardCharsets.UTF_8));
        } catch (Exception ex) {
            return false;
        }
    }

    public void acceptPush(Map<String, Object> payload) {
        Map<String, Object> repo = map(payload.get("repository"));
        String full = string(repo.get("full_name"));
        String ref = string(payload.get("ref"));
        if (full.isBlank() || !ref.startsWith("refs/heads/")) {
            return;

        }
        String branch = ref.substring("refs/heads/".length());
        Map<String, Object> pusher = map(payload.get("pusher"));
        Map<String, Object> sender = map(payload.get("sender"));
        String actor = string(sender.get("login"));
        if (actor.isBlank()) {
            actor = string(pusher.get("name"));

        }
        Object commitsValue = payload.get("commits");
        if (!(commitsValue instanceof List<?> commits)) {
            return;

        }
        LocalDateTime pushedAt = LocalDateTime.now();
        GitCommitActivity previousForBranch = repository.findFirstByRepositoryNameIgnoreCaseAndBranchNameOrderByPushedAtDescIdDesc(full, branch).orElse(null);
        for (Object item : commits) {
            Map<String, Object> c = map(item);
            String sha = string(c.get("id"));
            if (sha.isBlank() || repository.findByCommitSha(sha).isPresent()) {
                continue;

            }
            Map<String, Object> author = map(c.get("author"));
            GitCommitActivity activity = new GitCommitActivity();
            activity.setRepositoryName(full);
            activity.setBranchName(branch);
            activity.setCommitSha(sha);
            activity.setCommitMessage(string(c.get("message")));
            activity.setAuthorName(string(author.get("name")));
            activity.setAuthorEmail(string(author.get("email")));
            activity.setActorLogin(actor);
            activity.setCommittedAt(parseDate(string(c.get("timestamp"))));
            activity.setPushedAt(pushedAt);
            List<String> changed = new ArrayList<>();
            addPaths(changed, c.get("added"));
            addPaths(changed, c.get("modified"));
            addPaths(changed, c.get("removed"));
            Set<String> removedPaths = new HashSet<>();
            addPathsToSet(removedPaths, c.get("removed"));
            Map<String, Object> stats = map(c.get("stats"));
            try {
                String[] ownerRepo = full.split("/", 2);
                Map<String, Object> commitDetails = github.getCommitDetails(ownerRepo[0], ownerRepo[1], sha);
                Map<String, Object> detailStats = map(commitDetails.get("stats"));
                if (!detailStats.isEmpty()) {
                    stats = detailStats;

                }
                Object detailFiles = commitDetails.get("files");
                if (detailFiles instanceof List<?> fileList && !fileList.isEmpty()) {
                    changed.clear();
                    for (Object f : fileList) {
                        Map<String, Object> file = map(f);
                        String filename = string(file.get("filename"));
                        if (!filename.isBlank()) {
                            changed.add(filename);

                        }
                        if ("removed".equalsIgnoreCase(string(file.get("status")))) {
                            removedPaths.add(filename);

                        }
                    }
                }
            } catch (Exception ignored) {
                /* retain paths and stats supplied by the push webhook */ }
            activity.setChangedFilesJson(write(changed));
            activity.setAddedLines(integer(stats.get("additions")));
            activity.setDeletedLines(integer(stats.get("deletions")));
            Set<String> old = previousForBranch == null ? new HashSet<>() : readSet(previousForBranch.getFindingFingerprints());
            try {
                Set<String> current = new HashSet<>(old);
                for (String path : changed) {
                    current.removeIf(fingerprint -> fingerprint.startsWith(path + "|"));

                }
                Set<String> currentFileFindings = analyse(full, sha, changed.stream().filter(path -> !removedPaths.contains(path)).toList());
                current.addAll(currentFileFindings);
                Set<String> introduced = new HashSet<>(current);
                introduced.removeAll(old);
                Set<String> fixed = new HashSet<>(old);
                fixed.removeAll(current);
                activity.setFindingFingerprints(write(current));
                activity.setIntroducedIssues(previousForBranch == null ? 0 : introduced.size());
                activity.setFixedIssues(previousForBranch == null ? 0 : fixed.size());
                activity.setRemainingIssues(current.size());
                activity.setAnalysisStatus(previousForBranch == null ? "BASELINE" : "COMPLETED");
                activity.setAnalysisError(null);
            } catch (Exception ex) {
                activity.setAnalysisStatus("FAILED");
                activity.setAnalysisError(analysisError(ex));
                activity.setFindingFingerprints(write(old));
                activity.setIntroducedIssues(0);
                activity.setFixedIssues(0);
                activity.setRemainingIssues(old.size());
                LOGGER.error("Code analysis failed for commit {} in {}", sha, full, ex);
            }
            previousForBranch = repository.save(activity);
        }
    }

    private Set<String> analyse(String full, String sha, List<String> paths) throws Exception {
        Set<String> result = new HashSet<>();
        String[] parts = full.split("/", 2);
        for (String path : paths) {
            if (!path.toLowerCase(Locale.ROOT).endsWith(".java")) {
                continue;

            }
            String source = github.getFileContent(parts[0], parts[1], path, sha);
            java.nio.file.Path temp = java.nio.file.Files.createTempFile("codeinsight-", ".java");
            try {
                java.nio.file.Files.writeString(temp, source);
                for (var finding : analyzer.analyzeFile(temp.toFile())) {
                    result.add(path + "|" + finding.getIssueType() + "|" + normal(finding.getDescription()) + "|line:" + finding.getLineNumber());

                }
            } finally {
                java.nio.file.Files.deleteIfExists(temp);
            }
        }
        return result;
    }

    public Map<String, Object> dashboard(String repositoryName) {
        List<GitCommitActivity> rows = repositoryName == null || repositoryName.isBlank() ? repository.findTop200ByOrderByPushedAtDescIdDesc() : repository.findByRepositoryNameIgnoreCaseOrderByPushedAtDescIdDesc(repositoryName);
        Map<String, Map<String, Object>> devs = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        int introduced = 0, fixed = 0;
        for (GitCommitActivity a : rows) {
            String display = a.getAuthorName() == null || a.getAuthorName().isBlank() ? (a.getActorLogin() == null ? "Unknown" : a.getActorLogin()) : a.getAuthorName();
            String key = a.getAuthorEmail() == null || a.getAuthorEmail().isBlank() ? display : a.getAuthorEmail().toLowerCase(Locale.ROOT);
            Map<String, Object> d = devs.computeIfAbsent(key, k -> {
                Map<String, Object> x = new LinkedHashMap<>();
                x.put("developer", display);
                x.put("email", a.getAuthorEmail());
                x.put("pushActors", new TreeSet<String>(String.CASE_INSENSITIVE_ORDER));
                x.put("commits", 0);
                x.put("issuesIntroduced", 0);
                x.put("issuesFixed", 0);
                x.put("linesAdded", 0);
                x.put("linesDeleted", 0);
                return x;
            });
            if (a.getActorLogin() != null && !a.getActorLogin().isBlank()) {
                ((Set<String>) d.get("pushActors")).add(a.getActorLogin());

            }
            d.put("commits", (int) d.get("commits") + 1);
            d.put("issuesIntroduced", (int) d.get("issuesIntroduced") + nz(a.getIntroducedIssues()));
            d.put("issuesFixed", (int) d.get("issuesFixed") + nz(a.getFixedIssues()));
            d.put("linesAdded", (int) d.get("linesAdded") + nz(a.getAddedLines()));
            d.put("linesDeleted", (int) d.get("linesDeleted") + nz(a.getDeletedLines()));
            introduced += nz(a.getIntroducedIssues());
            fixed += nz(a.getFixedIssues());
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("totalCommits", rows.size());
        out.put("issuesIntroduced", introduced);
        out.put("issuesFixed", fixed);
        out.put("latestRemainingIssues", rows.isEmpty() ? 0 : nz(rows.get(0).getRemainingIssues()));
        out.put("developers", devs.values());
        out.put("activities", rows);
        out.put("analysisNote", "The first recorded push on a branch establishes its baseline; later pushes compare changed Java files against the previous tracked branch snapshot.");
        return out;
    }

    private void addPathsToSet(Set<String> out, Object v) {
        if (v instanceof List<?> l) {
            for (Object x : l) {
                if (x != null) {
                    out.add(String.valueOf(x));

                }
            }
        }
    }

    private Map<String, Object> map(Object o) {
        return o instanceof Map<?, ?> m ? (Map<String, Object>) m : Collections.emptyMap();
    }

    private String string(Object o) {
        return o == null ? "" : String.valueOf(o);
    }

    private int integer(Object o) {
        return o instanceof Number n ? n.intValue() : 0;
    }

    private int nz(Integer n) {
        return n == null ? 0 : n;
    }

    private LocalDateTime parseDate(String s) {
        try {
            return OffsetDateTime.parse(s).toLocalDateTime();
        } catch (Exception e) {
            return null;
        }
    }

    private String normal(String s) {
        return s == null ? "" : s.replaceAll("\s+", " ").trim();
    }

    private String analysisError(Exception ex) {
        String message = ex.getMessage();
        if (message == null || message.isBlank()) {
            message = ex.getClass().getSimpleName();
        }
        message = message.replaceAll("[\\r\\n\\t]+", " ").trim();
        return message.length() > 500 ? message.substring(0, 500) : message;
    }

    private void addPaths(List<String> out, Object v) {
        if (v instanceof List<?> l) {
            for (Object x : l) {
                if (x != null) {
                    out.add(String.valueOf(x));

                }
            }
        }
    }

    private String write(Object o) {
        try {
            return mapper.writeValueAsString(o);
        } catch (Exception e) {
            return "[]";
        }
    }

    private Set<String> readSet(String json) {
        try {
            return new HashSet<>(mapper.readValue(json, new TypeReference<List<String>>() {
            }));
        } catch (Exception e) {
            return Set.of();
        }
    }

    public void acceptPolledCommits(
            String fullRepositoryName,
            String branchName,
            List<Map<String, Object>> githubCommits) {

        if (githubCommits == null || githubCommits.isEmpty()) {
            return;
        }

        // GitHub returns commits newest first.
        // Process oldest first to maintain branch analysis order.
        List<Map<String, Object>> ordered
                = new ArrayList<>(githubCommits);

        Collections.reverse(ordered);

        for (Map<String, Object> githubCommit : ordered) {

            String sha = string(githubCommit.get("sha"));

            if (sha.isBlank()) {
                continue;
            }

            Map<String, Object> commitData
                    = map(githubCommit.get("commit"));

            Map<String, Object> authorData
                    = map(commitData.get("author"));

            // GitHub account associated with the commit author.
            Map<String, Object> githubAuthor
                    = map(githubCommit.get("author"));

            String authorLogin
                    = string(githubAuthor.get("login"));

            String authorName
                    = string(authorData.get("name"));

            String authorEmail
                    = string(authorData.get("email"));

            /*
         * If the commit already exists, update its author identity.
         * This also repairs older records that were saved without
         * the GitHub author's login.
             */
            Optional<GitCommitActivity> existing
                    = repository.findByCommitSha(sha);

            if (existing.isPresent()) {

                GitCommitActivity saved = existing.get();

                if (!authorLogin.isBlank()) {
                    saved.setActorLogin(authorLogin);
                }

                if (!authorName.isBlank()) {
                    saved.setAuthorName(authorName);
                }

                if (!authorEmail.isBlank()) {
                    saved.setAuthorEmail(authorEmail);
                }

                repository.save(saved);

                continue;
            }

            Map<String, Object> convertedCommit
                    = new HashMap<>();

            convertedCommit.put("id", sha);
            convertedCommit.put(
                    "message",
                    commitData.get("message")
            );

            convertedCommit.put(
                    "author",
                    authorData
            );

            convertedCommit.put(
                    "timestamp",
                    authorData.get("date")
            );

            Map<String, Object> repositoryData
                    = new HashMap<>();

            repositoryData.put(
                    "full_name",
                    fullRepositoryName
            );

            Map<String, Object> sender
                    = new HashMap<>();

            sender.put("login", authorLogin);

            Map<String, Object> payload
                    = new HashMap<>();

            payload.put("repository", repositoryData);

            payload.put(
                    "ref",
                    "refs/heads/" + branchName
            );

            payload.put("sender", sender);

            payload.put(
                    "commits",
                    List.of(convertedCommit)
            );

            // Reuse the existing storage and analysis pipeline.
            acceptPush(payload);
        }
    }

}
