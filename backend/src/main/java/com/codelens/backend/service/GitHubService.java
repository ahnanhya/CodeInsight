package com.codelens.backend.service;

import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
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
            builder.defaultHeader(
                    HttpHeaders.AUTHORIZATION,
                    "Bearer " + githubToken.trim()
            );
        }

        this.restClient = builder.build();
    }

    // Existing manual analysis endpoint compatibility.
    public List<Map<String, Object>> getPullRequests() {
        return getPullRequests("ahnanhya", "CodeInsight");
    }

    public List<Map<String, Object>> getPullRequests(
            String owner, String repo) {

        return restClient.get()
                .uri(
                        "/repos/{owner}/{repo}/pulls?state=open&per_page=100",
                        owner, repo
                )
                .retrieve()
                .body(
                        new ParameterizedTypeReference<List<Map<String, Object>>>() {
                }
                );
    }

    // Existing manual analysis endpoint compatibility.
    public List<Map<String, Object>> getPullRequestFiles(
            int pullRequestNumber) {

        return getPullRequestFiles(
                "ahnanhya",
                "CodeInsight",
                pullRequestNumber
        );
    }

    public List<Map<String, Object>> getPullRequestFiles(
            String owner,
            String repo,
            int pullRequestNumber) {

        return restClient.get()
                .uri(
                        "/repos/{owner}/{repo}/pulls/{number}/files?per_page=100",
                        owner,
                        repo,
                        pullRequestNumber
                )
                .retrieve()
                .body(
                        new ParameterizedTypeReference<List<Map<String, Object>>>() {
                }
                );
    }

    public String getLatestCommitSha(
            String owner,
            String repo,
            String branch) {

        List<Map<String, Object>> commits = restClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/repos/{owner}/{repo}/commits")
                        .queryParam("sha", branch)
                        .queryParam("per_page", 1)
                        .build(owner, repo))
                .retrieve()
                .body(new ParameterizedTypeReference<List<Map<String, Object>>>() {
                });

        if (commits == null || commits.isEmpty()) {
            return null;
        }

        Object sha = commits.get(0).get("sha");

        return sha instanceof String value ? value : null;
    }

    public Map<String, Object> getCommitDetails(
            String owner, String repo, String sha) {

        return restClient.get()
                .uri(
                        "/repos/{owner}/{repo}/commits/{sha}",
                        owner,
                        repo,
                        sha
                )
                .retrieve()
                .body(
                        new ParameterizedTypeReference<Map<String, Object>>() {
                }
                );
    }

    /**
     * Returns the recursive Git tree for a repository branch or commit SHA.
     */
    public Map<String, Object> getRepositoryTree(
            String owner, String repo, String ref) {

        return restClient.get()
                .uri(
                        "/repos/{owner}/{repo}/git/trees/{ref}?recursive=1",
                        owner,
                        repo,
                        ref
                )
                .retrieve()
                .body(
                        new ParameterizedTypeReference<Map<String, Object>>() {
                }
                );
    }

    public String getFileContent(
            String owner, String repo, String path, String ref) {

        Map<String, Object> response = restClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/repos/{owner}/{repo}/contents/")
                        .path(path)
                        .queryParam("ref", ref)
                        .build(owner, repo))
                .retrieve()
                .body(
                        new ParameterizedTypeReference<Map<String, Object>>() {
                }
                );

        if (response == null || response.get("content") == null) {
            throw new IllegalStateException(
                    "GitHub did not return file content for " + path
            );
        }

        byte[] decoded = java.util.Base64.getMimeDecoder()
                .decode((String) response.get("content"));

        return new String(
                decoded,
                java.nio.charset.StandardCharsets.UTF_8
        );
    }

    public String getFileContent(String contentsUrl) {

        Map<String, Object> response = restClient.get()
                .uri(URI.create(contentsUrl))
                .retrieve()
                .body(
                        new ParameterizedTypeReference<Map<String, Object>>() {
                }
                );

        if (response == null || response.get("content") == null) {
            throw new IllegalStateException(
                    "GitHub file content was not returned."
            );
        }

        byte[] decodedBytes = java.util.Base64.getMimeDecoder()
                .decode((String) response.get("content"));

        return new String(
                decodedBytes,
                java.nio.charset.StandardCharsets.UTF_8
        );
    }

    /**
     * Returns every branch, not just the first 100.
     */
    public List<Map<String, Object>> getBranches(
            String owner, String repo) {

        return getAllPages(
                "/repos/{owner}/{repo}/branches",
                owner,
                repo
        );
    }

    /**
     * Returns the complete commit history for the requested branch.
     */
    public List<Map<String, Object>> getBranchCommits(
            String owner, String repo, String branch) {

        return getAllPages(
                "/repos/{owner}/{repo}/commits?sha={branch}",
                owner,
                repo,
                branch
        );
    }

    /**
     * Returns all pull requests, including open, closed and merged PRs. Used by
     * the Developer Activity dashboard.
     */
    public List<Map<String, Object>> getDeveloperPullRequests(
            String owner, String repo) {

        return getAllPages(
                "/repos/{owner}/{repo}/pulls?state=all",
                owner,
                repo
        );
    }

    /**
     * Returns all issues for the repository. GitHub's issues endpoint also
     * returns pull requests, so callers should exclude entries containing the
     * "pull_request" key when counting actual issues.
     */
    public List<Map<String, Object>> getDeveloperIssues(
            String owner, String repo) {

        return getAllPages(
                "/repos/{owner}/{repo}/issues?state=all",
                owner,
                repo
        );
    }

    /**
     * Fetches a GitHub list endpoint page by page until the final page.
     */
    private List<Map<String, Object>> getAllPages(
            String endpoint, Object... uriVariables) {

        final int pageSize = 100;

        final String separator = endpoint.contains("?") ? "&" : "?";

        final String paginatedEndpoint = endpoint
                + separator
                + "per_page={pageSize}&page={page}";

        List<Map<String, Object>> allResults = new ArrayList<>();

        int page = 1;

        while (true) {

            Object[] variables = Arrays.copyOf(
                    uriVariables,
                    uriVariables.length + 2
            );

            variables[uriVariables.length] = pageSize;
            variables[uriVariables.length + 1] = page;

            List<Map<String, Object>> pageResults = restClient.get()
                    .uri(paginatedEndpoint, variables)
                    .retrieve()
                    .body(
                            new ParameterizedTypeReference<List<Map<String, Object>>>() {
                    }
                    );

            if (pageResults == null || pageResults.isEmpty()) {
                break;
            }

            allResults.addAll(pageResults);

            if (pageResults.size() < pageSize) {
                break;
            }

            page++;
        }

        return allResults;
    }

    /** Repository metadata used by Repository Insights. */
    public Map<String, Object> getRepositoryMetadata(String owner, String repo) {
        return restClient.get()
                .uri("/repos/{owner}/{repo}", owner, repo)
                .retrieve()
                .body(new ParameterizedTypeReference<Map<String, Object>>() { });
    }

    /** GitHub returns traffic views for the most recent 14 days. */
    public Map<String, Object> getRepositoryViews(String owner, String repo) {
        return restClient.get()
                .uri("/repos/{owner}/{repo}/traffic/views", owner, repo)
                .retrieve()
                .body(new ParameterizedTypeReference<Map<String, Object>>() { });
    }

    /** GitHub returns traffic clones for the most recent 14 days. */
    public Map<String, Object> getRepositoryClones(String owner, String repo) {
        return restClient.get()
                .uri("/repos/{owner}/{repo}/traffic/clones", owner, repo)
                .retrieve()
                .body(new ParameterizedTypeReference<Map<String, Object>>() { });
    }

}
