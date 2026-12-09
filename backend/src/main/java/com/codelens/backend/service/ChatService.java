
package com.codelens.backend.service;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.codelens.backend.entity.ChatConversation;
import com.codelens.backend.entity.ChatMessage;
import com.codelens.backend.repository.ChatConversationRepository;
import com.codelens.backend.repository.ChatMessageRepository;

@Service
public class ChatService {

    private final ChatConversationRepository conversationRepository;
    private final ChatMessageRepository messageRepository;
    private final OllamaAIService ollamaAIService;

    public ChatService(
            ChatConversationRepository conversationRepository,
            ChatMessageRepository messageRepository,
            OllamaAIService ollamaAIService) {

        this.conversationRepository = conversationRepository;
        this.messageRepository = messageRepository;
        this.ollamaAIService = ollamaAIService;
    }

    // Create a new conversation
    public ChatConversation createConversation() {

        ChatConversation conversation = new ChatConversation();
        conversation.setTitle("New Chat");

        return conversationRepository.save(conversation);
    }

    // Send a message and receive an AI response
    @Transactional
    public ChatMessage sendMessage(Long conversationId, String userMessage) {

        if (userMessage == null || userMessage.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Message cannot be empty");
        }

        ChatConversation conversation = conversationRepository
                .findById(conversationId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Conversation not found"));

        // Save the user's message
        ChatMessage userChat = new ChatMessage();
        userChat.setRole("user");
        userChat.setContent(userMessage.trim());
        userChat.setConversation(conversation);

        messageRepository.save(userChat);

        // Prepare previous conversation messages
        List<Map<String, String>> history = messageRepository
                .findByConversation_IdOrderByCreatedAtAsc(conversationId)
                .stream()
                .map(message -> Map.of(
                        "role", message.getRole(),
                        "content", message.getContent()))
                .toList();

        // Generate AI response
        String aiResponse = ollamaAIService.generateChatResponse(
                userMessage.trim(),
                history.subList(0, history.size() - 1));

        // Save AI response
        ChatMessage assistantChat = new ChatMessage();
        assistantChat.setRole("assistant");
        assistantChat.setContent(aiResponse);
        assistantChat.setConversation(conversation);

        if ("New Chat".equals(conversation.getTitle())) {
            String title = userMessage.trim();
            conversation.setTitle(
                    title.length() > 40
                            ? title.substring(0, 40) + "..."
                            : title);
        }

        conversationRepository.save(conversation);

        return messageRepository.save(assistantChat);
    }

    // Get all conversations
    public List<ChatConversation> getAllConversations() {
        return conversationRepository.findAll(
                org.springframework.data.domain.Sort
                        .by(org.springframework.data.domain.Sort.Direction.DESC,
                                "updatedAt"));
    }

    // Get messages from one conversation
    public List<ChatMessage> getMessages(Long conversationId) {

        if (!conversationRepository.existsById(conversationId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Conversation not found");
        }

        return messageRepository
                .findByConversation_IdOrderByCreatedAtAsc(conversationId);
    }

    // Delete a conversation and its messages
    public void deleteConversation(Long conversationId) {

        if (!conversationRepository.existsById(conversationId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Conversation not found");
        }

        conversationRepository.deleteById(conversationId);
    }
}
