
package com.codelens.backend.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import com.codelens.backend.entity.ChatConversation;
import com.codelens.backend.entity.ChatMessage;
import com.codelens.backend.service.ChatService;

@RestController
@RequestMapping("/api/chat")
@CrossOrigin(origins = "http://localhost:5173")
public class ChatController {

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    // Create a new conversation
    @PostMapping("/conversations")
    @ResponseStatus(HttpStatus.CREATED)
    public ChatConversation createConversation() {
        return chatService.createConversation();
    }

    // Get all conversations
    @GetMapping("/conversations")
    public List<ChatConversation> getAllConversations() {
        return chatService.getAllConversations();
    }

    // Get messages from a conversation
    @GetMapping("/conversations/{id}/messages")
    public List<ChatMessage> getMessages(@PathVariable Long id) {
        return chatService.getMessages(id);
    }

    // Send a message
    @PostMapping("/conversations/{id}/messages")
    public ChatMessage sendMessage(
            @PathVariable Long id,
            @RequestBody ChatRequest request) {

        return chatService.sendMessage(id, request.message());
    }

    // Delete a conversation
    @DeleteMapping("/conversations/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteConversation(@PathVariable Long id) {
        chatService.deleteConversation(id);
    }

    public record ChatRequest(String message) {}
}
