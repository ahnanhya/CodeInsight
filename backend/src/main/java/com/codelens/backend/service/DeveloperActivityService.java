
package com.codelens.backend.service;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.codelens.backend.entity.ConnectedRepository;
import com.codelens.backend.entity.GitCommitActivity;
import com.codelens.backend.entity.User;
import com.codelens.backend.repository.ConnectedRepositoryRepository;
import com.codelens.backend.repository.GitCommitActivityRepository;
import com.codelens.backend.repository.UserRepository;

@Service
public class DeveloperActivityService {

    private final UserRepository users;
    private final ConnectedRepositoryRepository repositories;
    private final GitCommitActivityRepository commits;
    private final GitHubService github;
    private final GitActivityService gitActivityService;

    public DeveloperActivityService(
            UserRepository users,
            ConnectedRepositoryRepository repositories,
            GitCommitActivityRepository commits,
            GitHubService github,
            GitActivityService gitActivityService) {

        this.users = users;
        this.repositories = repositories;
        this.commits = commits;
        this.github = github;
        this.gitActivityService = gitActivityService;
    }

    public Map<String, Object> getActivity(
            String email,
            String repositoryFilter) {

        User user = users.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Account not found."
                ));

        String login = user.getGithubUsername() == null
                ? ""
                : user.getGithubUsername().trim();

        if (login.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Add your GitHub username in Account before opening Developer Activity."
            );
        }

        List<ConnectedRepository> connected =
                repositories.findAllByUser_IdOrderByConnectedAtDesc(
                        user.getId()
                );

        if (repositoryFilter != null && !repositoryFilter.isBlank()) {

            connected = connected.stream()
                    .filter(repo ->
                            repo.getFullName().equalsIgnoreCase(repositoryFilter))
                    .toList();
        }

        // Synchronize GitHub commit history before calculating dashboard data.
        synchronizeCommitHistory(connected);

        Map<String, Integer> daily = new TreeMap<>();

        List<Map<String, Object>> activityRows = new ArrayList<>();
        List<Map<String, Object>> repoStats = new ArrayList<>();

        int commitCount = 0;
        int added = 0;
        int deleted = 0;
        int introduced = 0;
        int fixed = 0;

        int prsCreated = 0;
        int prsMerged = 0;
        int issuesOpened = 0;
        int issuesClosed = 0;

        int reviews = 0;

        LocalDate since = LocalDate.now().minusDays(364);

        for (ConnectedRepository repo : connected) {

            int repoCommits = 0;
            int repoPrs = 0;
            int repoIssues = 0;

            List<GitCommitActivity> repositoryCommits =
                    commits.findByRepositoryNameIgnoreCaseOrderByPushedAtDescIdDesc(
                            repo.getFullName()
                    );

            for (GitCommitActivity commit : repositoryCommits) {

                boolean mine =
                        login.equalsIgnoreCase(nvl(commit.getActorLogin()))
                        || (commit.getAuthorEmail() != null
                        && user.getEmail() != null
                        && commit.getAuthorEmail().equalsIgnoreCase(
                                user.getEmail()
                        ));

                if (!mine) {
                    continue;
                }

                LocalDate date = commit.getCommittedAt() != null
                        ? commit.getCommittedAt().toLocalDate()
                        : commit.getPushedAt().toLocalDate();

                if (date.isBefore(since)) {
                    continue;
                }

                commitCount++;
                repoCommits++;

                added += nz(commit.getAddedLines());
                deleted += nz(commit.getDeletedLines());

                introduced += nz(commit.getIntroducedIssues());
                fixed += nz(commit.getFixedIssues());

                daily.merge(date.toString(), 1, Integer::sum);

                Map<String, Object> row = new LinkedHashMap<>();

                row.put("type", "COMMIT");
                row.put("repository", repo.getFullName());
                row.put("message", commit.getCommitMessage());
                row.put("date", date.toString());
                row.put("sha", commit.getCommitSha());

                activityRows.add(row);
            }

            String owner = repo.getOwner();
            String repoName = repo.getRepoName();

            // Pull request activity.
            List<Map<String, Object>> pulls;
            try {
                pulls = github.getDeveloperPullRequests(owner, repoName);
            } catch (Exception ex) {
                pulls = Collections.emptyList();
                System.err.println(
                        "Could not load pull requests for "
                        + repo.getFullName()
                        + ": "
                        + ex.getMessage()
                );
            }

            for (Map<String, Object> pr : pulls) {

                Map<String, Object> author = map(pr.get("user"));

                if (!login.equalsIgnoreCase(str(author.get("login")))) {
                    continue;
                }

                if (recent(str(pr.get("created_at")), since)) {
                    prsCreated++;
                    repoPrs++;
                }

                if (pr.get("merged_at") != null
                        && recent(str(pr.get("merged_at")), since)) {

                    prsMerged++;
                }
            }

            // Issue activity.
            List<Map<String, Object>> issues;
            try {
                issues = github.getDeveloperIssues(owner, repoName);
            } catch (Exception ex) {
                issues = Collections.emptyList();
                System.err.println(
                        "Could not load issues for "
                        + repo.getFullName()
                        + ": "
                        + ex.getMessage()
                );
            }

            for (Map<String, Object> issue : issues) {

                // GitHub's issues endpoint also returns pull requests.
                if (issue.containsKey("pull_request")) {
                    continue;
                }

                Map<String, Object> author = map(issue.get("user"));

                boolean createdByMe =
                        login.equalsIgnoreCase(
                                str(author.get("login"))
                        );

                if (createdByMe
                        && recent(str(issue.get("created_at")), since)) {

                    issuesOpened++;
                    repoIssues++;
                }

                Map<String, Object> closer =
                        map(issue.get("closed_by"));

                if ("closed".equalsIgnoreCase(
                        str(issue.get("state")))
                        && login.equalsIgnoreCase(
                                str(closer.get("login")))
                        && recent(str(issue.get("closed_at")), since)) {

                    issuesClosed++;
                }
            }

            Map<String, Object> repositoryStats =
                    new LinkedHashMap<>();

            repositoryStats.put("repository", repo.getFullName());
            repositoryStats.put("commits", repoCommits);
            repositoryStats.put("pullRequests", repoPrs);
            repositoryStats.put("issues", repoIssues);

            repoStats.add(repositoryStats);
        }

        Map<String, Object> metrics = new LinkedHashMap<>();

        metrics.put("commits", commitCount);
        metrics.put("pullRequestsCreated", prsCreated);
        metrics.put("pullRequestsMerged", prsMerged);
        metrics.put("issuesOpened", issuesOpened);
        metrics.put("issuesClosedByYou", issuesClosed);
        metrics.put("reviewsSubmitted", reviews);
        metrics.put("linesAdded", added);
        metrics.put("linesDeleted", deleted);
        metrics.put("codeFindingsIntroduced", introduced);
        metrics.put("codeFindingsFixed", fixed);

        Map<String, Object> result = new LinkedHashMap<>();

        result.put("githubUsername", login);
        result.put("repositories", repoStats);
        result.put("metrics", metrics);

        result.put(
                "dailyActivity",
                daily.entrySet().stream()
                        .map(entry -> {
                            Map<String, Object> item =
                                    new LinkedHashMap<>();

                            item.put("date", entry.getKey());
                            item.put("count", entry.getValue());

                            return item;
                        })
                        .toList()
        );

        result.put(
                "recentActivity",
                activityRows.stream()
                        .limit(50)
                        .toList()
        );

        result.put("period", "Last 365 days");

        result.put(
                "note",
                "Commit history is synchronized from connected GitHub repositories. " +
                "Code-finding metrics use activity recorded by CodeInsight. " +
                "Review count is not yet implemented."
        );

        return result;
    }

    /**
     * Retrieves branches and their commit histories from GitHub.
     * Existing commits are not inserted twice.
     */
    private void synchronizeCommitHistory(
            List<ConnectedRepository> connectedRepositories) {

        for (ConnectedRepository repo : connectedRepositories) {

            try {

                List<Map<String, Object>> branches =
                        github.getBranches(
                                repo.getOwner(),
                                repo.getRepoName()
                        );

                for (Map<String, Object> branch : branches) {

                    String branchName = str(branch.get("name"));

                    if (branchName.isBlank()) {
                        continue;
                    }

                    List<Map<String, Object>> branchCommits =
                            github.getBranchCommits(
                                    repo.getOwner(),
                                    repo.getRepoName(),
                                    branchName
                            );

                    gitActivityService.acceptPolledCommits(
                            repo.getFullName(),
                            branchName,
                            branchCommits
                    );
                }

            } catch (Exception ex) {

                // Keep other repositories available if one repository fails.
                System.err.println(
                        "Could not synchronize commits for "
                        + repo.getFullName()
                        + ": "
                        + ex.getMessage()
                );
            }
        }
    }

    private boolean recent(String value, LocalDate since) {

        try {
            return !OffsetDateTime.parse(value)
                    .toLocalDate()
                    .isBefore(since);

        } catch (Exception ex) {
            return false;
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> map(Object value) {

        return value instanceof Map<?, ?> map
                ? (Map<String, Object>) map
                : Collections.emptyMap();
    }

    private String str(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private String nvl(String value) {
        return value == null ? "" : value;
    }

    private int nz(Integer value) {
        return value == null ? 0 : value;
    }
}
