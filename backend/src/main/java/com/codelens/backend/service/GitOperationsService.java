package com.codelens.backend.service;

import com.codelens.backend.entity.ConnectedRepository;
import com.codelens.backend.entity.User;
import com.codelens.backend.repository.ConnectedRepositoryRepository;
import com.codelens.backend.repository.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.client.RestClient;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;

@Service
public class GitOperationsService {
    private final ConnectedRepositoryRepository repositories;
    private final UserRepository users;
    private final ObjectMapper mapper;
    private final RestClient github;
    private final RepositoryAnalysisService repositoryAnalysisService;

    public GitOperationsService(ConnectedRepositoryRepository repositories,
            UserRepository users, ObjectMapper mapper, RepositoryAnalysisService repositoryAnalysisService,
            @Value("${github.token:}") String token) {
        this.repositories = repositories;
        this.users = users;
        this.mapper = mapper;
        this.repositoryAnalysisService = repositoryAnalysisService;
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.github.com")
                .defaultHeader(HttpHeaders.ACCEPT, "application/vnd.github+json")
                .defaultHeader("X-GitHub-Api-Version", "2022-11-28");
        if (token != null && !token.isBlank()) {
            builder.defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token.trim());
        }
        this.github = builder.build();
    }

    public List<Map<String, Object>> branches(String email, Long repositoryId) {
        ConnectedRepository repo = ownedRepository(email, repositoryId);
        return github.get().uri("/repos/{owner}/{repo}/branches?per_page=100", repo.getOwner(), repo.getRepoName())
                .retrieve().body(new ParameterizedTypeReference<>() {});
    }


    public Map<String, Object> createBranch(String email, Long repositoryId, String branchName, String sourceBranch) {
        ConnectedRepository repo = ownedRepository(email, repositoryId);
        String name = safeBranch(branchName);
        String source = safeBranch(sourceBranch);
        JsonNode sourceRef = github.get().uri("/repos/{o}/{r}/git/ref/heads/{ref}", repo.getOwner(), repo.getRepoName(), source)
                .retrieve().body(JsonNode.class);
        String sha = sourceRef.path("object").path("sha").asText();
        ObjectNode body = mapper.createObjectNode();
        body.put("ref", "refs/heads/" + name); body.put("sha", sha);
        JsonNode created = github.post().uri("/repos/{o}/{r}/git/refs", repo.getOwner(), repo.getRepoName())
                .body(body).retrieve().body(JsonNode.class);
        return Map.of("message", "Branch created.", "branch", name, "sha", created.path("object").path("sha").asText());
    }

    public Map<String, Object> deleteBranch(String email, Long repositoryId, String branchName) {
        ConnectedRepository repo = ownedRepository(email, repositoryId);
        String name = safeBranch(branchName);
        if (name.equals(repo.getDefaultBranch())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The repository default branch cannot be deleted here.");
        }
        github.delete().uri("/repos/{o}/{r}/git/refs/heads/{ref}", repo.getOwner(), repo.getRepoName(), name)
                .retrieve().toBodilessEntity();
        return Map.of("message", "Branch deleted.", "branch", name);
    }

    public Map<String, Object> tree(String email, Long repositoryId, String branch) {
        ConnectedRepository repo = ownedRepository(email, repositoryId);
        String ref = safeBranch(branch);
        JsonNode commit = github.get().uri("/repos/{o}/{r}/commits/{ref}", repo.getOwner(), repo.getRepoName(), ref)
                .retrieve().body(JsonNode.class);
        String treeSha = commit.path("commit").path("tree").path("sha").asText();
        JsonNode tree = github.get().uri("/repos/{o}/{r}/git/trees/{sha}?recursive=1", repo.getOwner(), repo.getRepoName(), treeSha)
                .retrieve().body(JsonNode.class);
        return mapper.convertValue(tree, new com.fasterxml.jackson.core.type.TypeReference<>() {});
    }

    public Map<String, Object> file(String email, Long repositoryId, String branch, String path) {
        ConnectedRepository repo = ownedRepository(email, repositoryId);
        validatePath(path);
        JsonNode response = github.get().uri(builder -> builder
                .path("/repos/{o}/{r}/contents/").path(path)
                .queryParam("ref", "{ref}")
                .build(repo.getOwner(), repo.getRepoName(), safeBranch(branch)))
                .retrieve().body(JsonNode.class);
        String encoded = response.path("content").asText().replaceAll("\\s", "");
        String content = new String(Base64.getDecoder().decode(encoded), StandardCharsets.UTF_8);
        return Map.of("path", response.path("path").asText(path), "sha", response.path("sha").asText(), "content", content,
                "htmlUrl", response.path("html_url").asText(""));
    }

    public Map<String, Object> commit(String email, Long repositoryId, String branch,
            String message, Map<String, String> files) {
        ConnectedRepository repo = ownedRepository(email, repositoryId);
        String ref = safeBranch(branch);
        if (message == null || message.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Commit message is required.");
        if (files == null || files.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Add at least one file to commit.");
        if (files.size() > 30) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A single commit can contain at most 30 files.");

        JsonNode branchData = github.get().uri("/repos/{o}/{r}/git/ref/heads/{ref}", repo.getOwner(), repo.getRepoName(), ref)
                .retrieve().body(JsonNode.class);
        String parentSha = branchData.path("object").path("sha").asText();
        JsonNode parentCommit = github.get().uri("/repos/{o}/{r}/git/commits/{sha}", repo.getOwner(), repo.getRepoName(), parentSha)
                .retrieve().body(JsonNode.class);
        String baseTreeSha = parentCommit.path("tree").path("sha").asText();

        ArrayNode tree = mapper.createArrayNode();
        for (Map.Entry<String, String> file : files.entrySet()) {
            validatePath(file.getKey());
            if (file.getValue() == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "File content cannot be empty/null.");
            ObjectNode blob = mapper.createObjectNode();
            blob.put("content", file.getValue());
            blob.put("encoding", "utf-8");
            JsonNode createdBlob = github.post().uri("/repos/{o}/{r}/git/blobs", repo.getOwner(), repo.getRepoName())
                    .body(blob).retrieve().body(JsonNode.class);
            ObjectNode item = mapper.createObjectNode();
            item.put("path", file.getKey()); item.put("mode", "100644"); item.put("type", "blob");
            item.put("sha", createdBlob.path("sha").asText()); tree.add(item);
        }
        ObjectNode treeBody = mapper.createObjectNode(); treeBody.put("base_tree", baseTreeSha); treeBody.set("tree", tree);
        JsonNode newTree = github.post().uri("/repos/{o}/{r}/git/trees", repo.getOwner(), repo.getRepoName())
                .body(treeBody).retrieve().body(JsonNode.class);
        ObjectNode commitBody = mapper.createObjectNode(); commitBody.put("message", message.trim());
        commitBody.put("tree", newTree.path("sha").asText());
        commitBody.putArray("parents").add(parentSha);
        JsonNode newCommit = github.post().uri("/repos/{o}/{r}/git/commits", repo.getOwner(), repo.getRepoName())
                .body(commitBody).retrieve().body(JsonNode.class);
        ObjectNode update = mapper.createObjectNode(); update.put("sha", newCommit.path("sha").asText()); update.put("force", false);
        JsonNode updatedRef = github.patch().uri("/repos/{o}/{r}/git/refs/heads/{ref}", repo.getOwner(), repo.getRepoName(), ref)
                .body(update).retrieve().body(JsonNode.class);
        String pushedSha = newCommit.path("sha").asText();
        Map<String, Object> result = new java.util.LinkedHashMap<>();
        result.put("message", "Changes committed and pushed to GitHub.");
        result.put("branch", ref); result.put("commitSha", pushedSha);
        result.put("commitUrl", newCommit.path("html_url").asText());
        result.put("ref", updatedRef.path("ref").asText());
        try {
            var analysis = repositoryAnalysisService.analyze(repo, ref, pushedSha);
            result.put("analysisStatus", "COMPLETED");
            result.put("analysisReviewId", analysis.reviewId());
            result.put("analysisQualityScore", analysis.qualityScore());
            result.put("analysisFindingCount", analysis.findings() == null ? 0 : analysis.findings().size());
        } catch (Exception analysisError) {
            result.put("analysisStatus", "FAILED");
            result.put("analysisMessage", "Push succeeded, but post-push analysis failed: " + analysisError.getMessage());
        }
        return result;
    }

    private ConnectedRepository ownedRepository(String email, Long id) {
        // The shared GitHub token is configured server-side and is never sent to the browser.
        // GitHub will return 401/403 with a useful response if it is missing or under-scoped.
        User user = users.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found."));
        return repositories.findByIdAndUser_Id(id, user.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Connected repository not found."));
    }
    private String safeBranch(String branch) {
        if (branch == null || branch.isBlank() || branch.contains("..") || branch.startsWith("-") || branch.contains(" "))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A valid branch name is required.");
        return branch;
    }
    private void validatePath(String path) {
        if (path == null || path.isBlank() || path.startsWith("/") || path.contains("..") || path.length() > 500)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid repository file path.");
    }
}
