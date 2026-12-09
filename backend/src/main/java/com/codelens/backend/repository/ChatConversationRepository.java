// ChatConversationRepository manages conversations: create, find and delete.
package com.codelens.backend.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.codelens.backend.entity.ChatConversation;

public interface ChatConversationRepository
        extends JpaRepository<ChatConversation, Long> {
}
