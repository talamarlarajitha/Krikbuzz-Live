package com.Krikbuzz.main.chat;

import com.Krikbuzz.main.user.User;
import com.Krikbuzz.main.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class ChatService {

    private final ChatMessageRepository chatRepository;
    private final UserRepository userRepository;
    private final GeminiModerationService geminiModerationService;

    private final ConcurrentHashMap<Long, Deque<Instant>> rateLimits =
            new ConcurrentHashMap<>();

    public ChatService(
            ChatMessageRepository chatRepository,
            UserRepository userRepository,
            GeminiModerationService geminiModerationService) {

        this.chatRepository = chatRepository;
        this.userRepository = userRepository;
        this.geminiModerationService = geminiModerationService;
    }

    @Transactional
    public ChatMessageResponse sendMessage(String email, String text) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "User not found"));

        if (text == null || text.isBlank()
                || text.trim().length() > 500) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Message must contain 1 to 500 characters");
        }

        checkRateLimit(user.getId());

        String cleaned = text.trim();

        // AI moderation happens before saving the message.
        boolean allowed = geminiModerationService.isAllowed(cleaned);

        if (!allowed) {
            throw new ResponseStatusException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "Your message was blocked by AI moderation");
        }

        ChatMessage saved = chatRepository.save(
                new ChatMessage(user, cleaned));

        return ChatMessageResponse.from(saved);
    }

    private void checkRateLimit(Long userId) {

        Deque<Instant> timestamps =
                rateLimits.computeIfAbsent(
                        userId, id -> new ArrayDeque<>());

        synchronized (timestamps) {

            Instant now = Instant.now();

            while (!timestamps.isEmpty()
                    && Duration.between(
                    timestamps.peekFirst(), now).toMillis() >= 10000) {
                timestamps.removeFirst();
            }

            if (timestamps.size() >= 5) {
                throw new ResponseStatusException(
                        HttpStatus.TOO_MANY_REQUESTS,
                        "Maximum 5 messages allowed in 10 seconds");
            }

            timestamps.addLast(now);
        }
    }

    @Transactional(readOnly = true)
    public List<ChatMessageResponse> getRecentMessages() {

        return chatRepository.findTop50ByOrderByCreatedAtDesc()
                .stream()
                .map(ChatMessageResponse::from)
                .toList();
    }
}