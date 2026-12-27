package com.Krikbuzz.main.chat;

import java.time.LocalDateTime;

public record ChatMessageResponse(
        Long id,
        Long userId,
        String senderName,
        String message,
        LocalDateTime createdAt
) {
    public static ChatMessageResponse from(ChatMessage chat) {
        return new ChatMessageResponse(
                chat.getId(),
                chat.getUser().getId(),
                chat.getUser().getName(),
                chat.getMessage(),
                chat.getCreatedAt()
        );
    }
}