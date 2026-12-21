package com.codelens.backend.controller;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;

class AuthExceptionHandlerTest {

    @Test
    void includesResponseStatusReasonInTheApiErrorBody() {
        AuthExceptionHandler handler = new AuthExceptionHandler();
        ResponseStatusException exception = new ResponseStatusException(
                HttpStatus.BAD_GATEWAY, "GitHub denied access to this repository.");

        ResponseEntity<Map<String, String>> response =
                handler.handleResponseStatus(exception);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_GATEWAY);
        assertThat(response.getBody())
                .containsEntry("message", "GitHub denied access to this repository.");
    }
}
