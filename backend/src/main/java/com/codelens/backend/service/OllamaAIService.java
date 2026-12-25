
package com.codelens.backend.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class OllamaAIService {

    @Value("${ollama.api.url}")
    private String apiUrl;

    @Value("${ollama.chat.api.url}")
    private String chatApiUrl;

    @Value("${ollama.model}")
    private String model;

    private final RestClient restClient = RestClient.create();

    // Existing AI recommendation feature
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

                Respond in exactly 2 short sentences:
                1. State why this is a problem.
                2. Give one practical fix.

                Do not include headings, lists, examples, code blocks, or markdown.
                Keep the complete answer under 180 characters.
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

    // New independent AI chatbot feature
    public String generateChatResponse(
            String userMessage,
            List<Map<String, String>> conversationHistory) {

        List<Map<String, String>> messages = new ArrayList<>();

        messages.add(Map.of(
                "role", "system",
                "content", """
                        You are CodeLens AI, a helpful general-purpose AI assistant.

                        Answer questions about programming, Java, debugging,
                        databases, GitHub, technology, education and general topics.

                        You can also help users understand code and improve it.

                        Give clear, friendly and useful answers.
                        Explain difficult concepts in simple language when appropriate.
                        Do not limit your answers to code review recommendations.
                        """
        ));

        if (conversationHistory != null) {
            messages.addAll(conversationHistory);
        }

        messages.add(Map.of(
                "role", "user",
                "content", userMessage
        ));

        Map<?, ?> response = restClient.post()
                .uri(chatApiUrl)
                .body(Map.of(
                        "model", model,
                        "messages", messages,
                        "stream", false
                ))
                .retrieve()
                .body(Map.class);

        if (response == null || response.get("message") == null) {
            throw new RuntimeException(
                    "Ollama returned an empty chat response.");
        }

        Map<?, ?> message = (Map<?, ?>) response.get("message");

        if (message.get("content") == null) {
            throw new RuntimeException(
                    "Ollama returned empty chat content.");
        }

        return message.get("content").toString().trim();
    }
}
