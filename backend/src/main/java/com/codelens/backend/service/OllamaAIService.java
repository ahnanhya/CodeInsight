// Sends detected Java issues to Llama 3.2.
// Requests an explanation and improvement recommendation.
// Receives the AI-generated response.
// Returns that response to the backend.

package com.codelens.backend.service;

import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class OllamaAIService {

    @Value("${ollama.api.url}")
    private String apiUrl;

    @Value("${ollama.model}")
    private String model;

    private final RestClient restClient = RestClient.create();

    public String generateRecommendation(
            String issueType,
            String description,
            String severity) {

        String prompt = """
                You are a Java code review assistant.

                Analyze this detected Java code issue.

                Issue type: %s
                Description: %s
                Severity: %s

                Provide:
                1. A simple explanation of why this is a problem.
                2. A practical recommendation to fix it.

                Keep the answer clear and concise.
                """.formatted(issueType, description, severity);

        Map<?, ?> response = restClient.post()
                .uri(apiUrl)
                .body(Map.of(
                        "model", model,
                        "prompt", prompt,
                        "stream", false
                ))
                .retrieve()
                .body(Map.class);

        if (response == null || response.get("response") == null) {
            throw new RuntimeException(
                    "Ollama returned an empty response.");
        }

        return response.get("response").toString().trim();
    }
}
