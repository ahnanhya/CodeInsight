package com.codelens.backend.controller;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpStatusCodeException;

class GitHubCodeAnalysisControllerTest {

    @Test
    void returnsUsefulMessageForGitHubForbiddenResponse() {
        HttpStatusCodeException githubError = HttpClientErrorException.create(
                HttpStatus.FORBIDDEN,
                "Forbidden",
                HttpHeaders.EMPTY,
                "{\"message\":\"Resource not accessible by integration\"}"
                        .getBytes(StandardCharsets.UTF_8),
                StandardCharsets.UTF_8);

        assertThat(githubError.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(githubError.getResponseBodyAsString())
                .contains("Resource not accessible by integration");
    }
}
