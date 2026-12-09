// ChatMessageRepository retrieves messages belonging to a conversation in chronological order.
package com.codelens.backend.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.codelens.backend.entity.ChatMessage;

public interface ChatMessageRepository
        extends JpaRepository<ChatMessage, Long> {

    List<ChatMessage> findByConversation_IdOrderByCreatedAtAsc(Long conversationId);
}
