package com.Krikbuzz.main.chat;

import com.Krikbuzz.main.user.User;
import org.springframework.http.HttpStatus;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private final ChatService chatService;
    private final SimpMessagingTemplate messagingTemplate;

    public ChatController(
            ChatService chatService,
            SimpMessagingTemplate messagingTemplate) {
        this.chatService = chatService;
        this.messagingTemplate = messagingTemplate;
    }

    @GetMapping("/messages")
    public List<ChatMessageResponse> getMessages() {
        return chatService.getRecentMessages();
    }

    @PostMapping("/messages")
    @ResponseStatus(HttpStatus.CREATED)
    public ChatMessageResponse sendMessage(
            @AuthenticationPrincipal User user,
            @RequestBody Map<String, String> request) {

        if (user == null) {
            throw new org.springframework.web.server.ResponseStatusException(
                    HttpStatus.UNAUTHORIZED, "Please log in");
        }

        ChatMessageResponse response =
                chatService.sendMessage(
                        user.getEmail(),
                        request.get("message")
                );

        messagingTemplate.convertAndSend("/topic/chat", response);

        return response;
    }
}