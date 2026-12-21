package com.codelens.backend.service;

import java.net.URI;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class GitHubService {

    private final RestClient restClient;

    public GitHubService(@Value("${github.token:}") String githubToken) {
        RestClient.Builder builder = RestClient.builder()
                .baseUrl("https://api.github.com")
                .defaultHeader(HttpHeaders.ACCEPT, "application/vnd.github+json")
                .defaultHeader("X-GitHub-Api-Version", "2022-11-28");

        if (githubToken != null && !githubToken.isBlank()) {
            builder.defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + githubToken.trim());
        }
        this.restClient = builder.build();
    }

    // Kept for compatibility with the existing manual analysis endpoint.
    public List<Map<String, Object>> getPullRequests() {
        return getPullRequests("ahnanhya", "CodeInsight");
    }

    public List<Map<String, Object>> getPullRequests(String owner, String repo) {
        return restClient.get()
                .uri("/repos/{owner}/{repo}/pulls?state=open&per_page=100", owner, repo)
                .retrieve()
                .body(new ParameterizedTypeReference<List<Map<String, Object>>>() {
                });
    }

    // Kept for compatibility with the existing manual analysis endpoint.
    public List<Map<String, Object>> getPullRequestFiles(int pullRequestNumber) {
        return getPullRequestFiles("ahnanhya", "CodeInsight", pullRequestNumber);
    }

    public List<Map<String, Object>> getPullRequestFiles(
            String owner, String repo, int pullRequestNumber) {
        return restClient.get()
                .uri("/repos/{owner}/{repo}/pulls/{number}/files?per_page=100",
                        owner, repo, pullRequestNumber)
                .retrieve()
                .body(new ParameterizedTypeReference<List<Map<String, Object>>>() {
                });
    }

    public Map<String, Object> getCommitDetails(String owner, String repo, String sha) {
        return restClient.get()
                .uri("/repos/{owner}/{repo}/commits/{sha}", owner, repo, sha)
                .retrieve()
                .body(new ParameterizedTypeReference<Map<String, Object>>() {
                });
    }

    public String getFileContent(String owner, String repo, String path, String ref) {
        Map<String, Object> response = restClient.get()
                .uri(uriBuilder -> uriBuilder.path("/repos/{owner}/{repo}/contents/")
                        .path(path).queryParam("ref", ref).build(owner, repo))
                .retrieve().body(new ParameterizedTypeReference<Map<String, Object>>() {
                });
        if (response == null || response.get("content") == null) {
            throw new IllegalStateException("GitHub did not return file content for " + path);
        }
        byte[] decoded = java.util.Base64.getMimeDecoder().decode((String) response.get("content"));
        return new String(decoded, java.nio.charset.StandardCharsets.UTF_8);
    }

    public String getFileContent(String contentsUrl) {
        Map<String, Object> response = restClient.get()
                .uri(URI.create(contentsUrl))
                .retrieve()
                .body(new ParameterizedTypeReference<Map<String, Object>>() {
                });

        if (response == null || response.get("content") == null) {
            throw new IllegalStateException("GitHub file content was not returned.");
        }

        byte[] decodedBytes = java.util.Base64.getMimeDecoder()
                .decode((String) response.get("content"));
        return new String(decodedBytes, java.nio.charset.StandardCharsets.UTF_8);
    }

    public List<Map<String, Object>> getBranches(String owner, String repo) {
        return restClient.get()
                .uri("/repos/{owner}/{repo}/branches?per_page=100",
                        owner, repo)
                .retrieve()
                .body(new ParameterizedTypeReference<List<Map<String, Object>>>() {
                });
    }

    public List<Map<String, Object>> getBranchCommits(
            String owner, String repo, String branch) {

        return restClient.get()
                .uri("/repos/{owner}/{repo}/commits?sha={branch}&per_page=100",
                        owner, repo, branch)
                .retrieve()
                .body(new ParameterizedTypeReference<List<Map<String, Object>>>() {
                });
    }

}
