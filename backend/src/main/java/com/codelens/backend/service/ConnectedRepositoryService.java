package com.codelens.backend.service;

import com.codelens.backend.dto.AddRepositoryRequest;
import com.codelens.backend.dto.ConnectedRepositoryResponse;
import com.codelens.backend.entity.ConnectedRepository;
import com.codelens.backend.entity.User;
import com.codelens.backend.repository.ConnectedRepositoryRepository;
import com.codelens.backend.repository.UserRepository;
import com.codelens.backend.repository.RepositoryTrafficSnapshotRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;

@Service
public class ConnectedRepositoryService {

    private final ConnectedRepositoryRepository repository;
    private final UserRepository userRepository;
    private final RepositoryTrafficSnapshotRepository trafficSnapshots;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final String githubToken;

    public ConnectedRepositoryService(
        ConnectedRepositoryRepository repository,
        UserRepository userRepository,
        RepositoryTrafficSnapshotRepository trafficSnapshots,
        ObjectMapper objectMapper,
        @Value("${github.token:}") String githubToken
    ) {
        this.repository = repository;
        this.userRepository = userRepository;
        this.trafficSnapshots = trafficSnapshots;
        this.objectMapper = objectMapper;
        this.githubToken = githubToken == null ? "" : githubToken.trim();
        this.httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();
    }

    @Transactional(readOnly = true)
    public List<ConnectedRepositoryResponse> getMyRepositories(String authenticatedEmail) {
        User user = findUser(authenticatedEmail);
        return repository.findAllByUser_IdOrderByConnectedAtDesc(user.getId())
            .stream().map(this::toResponse).toList();
    }

    @Transactional
    public ConnectedRepositoryResponse addRepository(
        String authenticatedEmail,
        AddRepositoryRequest request
    ) {
        User user = findUser(authenticatedEmail);
        String owner = request.getOwner().trim();
        String repoName = request.getRepoName().trim();
        String fullName = owner + "/" + repoName;

        if (repository.existsByUser_IdAndFullNameIgnoreCase(user.getId(), fullName)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This repository is already connected to your account.");
        }

        JsonNode githubRepo = fetchGithubRepository(owner, repoName);

        ConnectedRepository connected = new ConnectedRepository();
        connected.setOwner(githubRepo.path("owner").path("login").asText(owner));
        connected.setRepoName(githubRepo.path("name").asText(repoName));
        connected.setFullName(githubRepo.path("full_name").asText(fullName));
        connected.setHtmlUrl(githubRepo.path("html_url").asText("https://github.com/" + fullName));
        connected.setDescription(githubRepo.path("description").isNull()
            ? null : githubRepo.path("description").asText(null));
        connected.setDefaultBranch(githubRepo.path("default_branch").asText(""));
        connected.setVisibility(githubRepo.path("visibility").asText(
            githubRepo.path("private").asBoolean(false) ? "private" : "public"
        ));
        connected.setStargazersCount(githubRepo.path("stargazers_count").asInt(0));
        connected.setUser(user);

        return toResponse(repository.save(connected));
    }

    @Transactional(readOnly = true)
    public ConnectedRepository getOwnedRepository(String authenticatedEmail, Long repositoryId) {
        User user = findUser(authenticatedEmail);
        return repository.findByIdAndUser_Id(repositoryId, user.getId())
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Repository not found in your account."));
    }

    @Transactional
    public void removeRepository(String authenticatedEmail, Long repositoryId) {
        User user = findUser(authenticatedEmail);
        ConnectedRepository connected = repository.findByIdAndUser_Id(repositoryId, user.getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Repository not found in your account."));
        trafficSnapshots.deleteAllByRepository_Id(connected.getId());
        repository.delete(connected);
    }

    private JsonNode fetchGithubRepository(String owner, String repoName) {
        String url = "https://api.github.com/repos/" + owner + "/" + repoName;

        HttpRequest.Builder builder = HttpRequest.newBuilder()
            .uri(URI.create(url))
            .timeout(Duration.ofSeconds(20))
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .GET();

        if (!githubToken.isBlank()) {
            builder.header("Authorization", "Bearer " + githubToken);
        }

        try {
            HttpResponse<String> response = httpClient.send(
                builder.build(),
                HttpResponse.BodyHandlers.ofString()
            );

            if (response.statusCode() == 200) {
                return objectMapper.readTree(response.body());
            }
            if (response.statusCode() == 404) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    appendGitHubMessage(
                        "GitHub repository was not found or is not accessible with the configured GITHUB_TOKEN.",
                        response.body()));
            }
            if (response.statusCode() == 401 || response.statusCode() == 403) {
                String reason = response.statusCode() == 401
                    ? "GitHub rejected the configured GITHUB_TOKEN. Verify that it is valid."
                    : "GitHub denied access to this repository. Check the GITHUB_TOKEN repository permissions and API rate limit.";
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    appendGitHubMessage(reason, response.body()));
            }
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                appendGitHubMessage(
                    "GitHub could not complete the repository lookup. HTTP status: "
                        + response.statusCode() + ".",
                    response.body()));

        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "The GitHub request was interrupted. Please try again.");
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                "Could not read the response from GitHub.");
        }
    }

    private String appendGitHubMessage(String reason, String responseBody) {
        if (responseBody == null || responseBody.isBlank()) {
            return reason;
        }

        try {
            String githubMessage = objectMapper.readTree(responseBody)
                .path("message")
                .asText("");
            return githubMessage.isBlank()
                ? reason
                : reason + " GitHub reported: " + githubMessage;
        } catch (JsonProcessingException exception) {
            return reason;
        }
    }

    private User findUser(String email) {
        return userRepository.findByEmailIgnoreCase(email)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found."));
    }

    private ConnectedRepositoryResponse toResponse(ConnectedRepository item) {
        return new ConnectedRepositoryResponse(
            item.getId(),
            item.getOwner(),
            item.getRepoName(),
            item.getFullName(),
            item.getHtmlUrl(),
            item.getDescription(),
            item.getDefaultBranch(),
            item.getVisibility(),
            item.getStargazersCount(),
            item.getConnectedAt()
        );
    }
}
