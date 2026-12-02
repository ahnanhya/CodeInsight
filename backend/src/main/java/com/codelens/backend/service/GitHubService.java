// This service has two functions:
// - getPullRequests() — retrieves Pull Requests from your CodeLens repository.
// - getPullRequestFiles() — retrieves the changed files inside a Pull Request.

package com.codelens.backend.service;

import java.net.URI;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class GitHubService {

    private final RestClient restClient;

    public GitHubService(
            @Value("${github.token}") String githubToken) {

        this.restClient = RestClient.builder()
                .baseUrl("https://api.github.com")
                .defaultHeader(HttpHeaders.AUTHORIZATION,
                        "Bearer " + githubToken)
                .defaultHeader(HttpHeaders.ACCEPT,
                        "application/vnd.github+json")
                .defaultHeader("X-GitHub-Api-Version",
                        "2022-11-28")
                .build();
    }

    public List<Map<String, Object>> getPullRequests() {

        return restClient.get()
                .uri("/repos/ahnanhya/CodeLens/pulls")
                .retrieve()
                .body(new org.springframework.core.ParameterizedTypeReference<
                        List<Map<String, Object>>>() {});
    }

    public List<Map<String, Object>> getPullRequestFiles(int pullRequestNumber) {

        return restClient.get()
                .uri("/repos/ahnanhya/CodeLens/pulls/{number}/files",
                        pullRequestNumber)
                .retrieve()
                .body(new org.springframework.core.ParameterizedTypeReference<
                        List<Map<String, Object>>>() {});
    }
    
    public String getFileContent(String contentsUrl) {

        Map<String, Object> response = restClient.get()
                .uri(URI.create(contentsUrl))
                .retrieve()
                .body(new org.springframework.core.ParameterizedTypeReference<
                        Map<String, Object>>() {});

        if (response == null || response.get("content") == null) {
                throw new IllegalStateException("GitHub file content was not returned.");
        }

        String encodedContent = (String) response.get("content");

        byte[] decodedBytes = java.util.Base64.getMimeDecoder()
                .decode(encodedContent);

        return new String(decodedBytes, java.nio.charset.StandardCharsets.UTF_8);
    }

}
