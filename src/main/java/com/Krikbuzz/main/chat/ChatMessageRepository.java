package com.Krikbuzz.main.chat;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ChatMessageRepository
        extends JpaRepository<ChatMessage, Long> {

    @EntityGraph(attributePaths = "user")
    List<ChatMessage> findTop50ByOrderByCreatedAtDesc();
}