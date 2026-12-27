package com.Krikbuzz.main.chat;

import com.Krikbuzz.main.user.User;
import com.Krikbuzz.main.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ChatServiceTest {

    @Mock
    private ChatMessageRepository chatRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private GeminiModerationService geminiModerationService;

    @InjectMocks
    private ChatService chatService;

    private User user;

    @BeforeEach
    void setUp() {
        user = new User();
        ReflectionTestUtils.setField(user, "id", 1L);
        user.setName("Meera");
        user.setEmail("meera@example.com");
    }

    @Test
    void sendMessage_allowsSafeMessageAndSaves() {
        when(userRepository.findByEmail("meera@example.com")).thenReturn(Optional.of(user));
        when(geminiModerationService.isAllowed("What a six!")).thenReturn(true);
        when(chatRepository.save(any(ChatMessage.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ChatMessageResponse response =
                chatService.sendMessage("meera@example.com", "  What a six!  ");

        assertEquals("What a six!", response.message());
        assertEquals("Meera", response.senderName());
        verify(chatRepository).save(any(ChatMessage.class));
    }

    @Test
    void sendMessage_blocksAbusiveMessageBeforeSaving() {
        when(userRepository.findByEmail("meera@example.com")).thenReturn(Optional.of(user));
        when(geminiModerationService.isAllowed("harmful text")).thenReturn(false);

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> chatService.sendMessage("meera@example.com", "harmful text"));

        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, ex.getStatusCode());
        verify(chatRepository, never()).save(any());
    }

    @Test
    void sendMessage_rejectsBlankAndTooLongMessages() {
        when(userRepository.findByEmail("meera@example.com")).thenReturn(Optional.of(user));

        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ResponseStatusException.class,
                        () -> chatService.sendMessage("meera@example.com", "   "))
                        .getStatusCode());

        String overLimit = "a".repeat(501);
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ResponseStatusException.class,
                        () -> chatService.sendMessage("meera@example.com", overLimit))
                        .getStatusCode());
    }

    @Test
    void sendMessage_enforcesRateLimitOfFiveMessagesPerTenSeconds() {
        when(userRepository.findByEmail("meera@example.com")).thenReturn(Optional.of(user));
        when(geminiModerationService.isAllowed(anyString())).thenReturn(true);
        when(chatRepository.save(any(ChatMessage.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        for (int i = 0; i < 5; i++) {
            chatService.sendMessage("meera@example.com", "msg " + i);
        }

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> chatService.sendMessage("meera@example.com", "msg 6"));
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, ex.getStatusCode());
    }
}
