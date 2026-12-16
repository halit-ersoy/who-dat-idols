package com.ses.whodatidols.controller;

import com.ses.whodatidols.model.Message;
import com.ses.whodatidols.model.Person;
import com.ses.whodatidols.repository.MessageRepository;
import com.ses.whodatidols.repository.PersonRepository;
import com.ses.whodatidols.service.BadgeService;
import com.ses.whodatidols.service.WebPushOutboxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MessageNotificationControllerTest {

    private MessageRepository messageRepository;
    private PersonRepository personRepository;
    private WebPushOutboxService webPushOutboxService;
    private BadgeService badgeService;
    private SimpMessagingTemplate messagingTemplate;
    private MessageController messageController;
    private WebSocketChatController webSocketChatController;

    @BeforeEach
    void setUp() {
        messageRepository = mock(MessageRepository.class);
        personRepository = mock(PersonRepository.class);
        webPushOutboxService = mock(WebPushOutboxService.class);
        badgeService = mock(BadgeService.class);
        messagingTemplate = mock(SimpMessagingTemplate.class);
        messageController = new MessageController(messageRepository, personRepository, webPushOutboxService, badgeService);
        ReflectionTestUtils.setField(messageController, "messagingTemplate", messagingTemplate);
        webSocketChatController = new WebSocketChatController(
                messageRepository, personRepository, messagingTemplate, webPushOutboxService);
    }

    @Test
    void restSendMessagePublishesToCanonicalReceiverTopicAndOutbox() {
        UUID senderId = UUID.randomUUID();
        UUID receiverId = UUID.randomUUID();
        UUID messageId = UUID.randomUUID();

        Map<String, Object> senderInfo = new HashMap<>();
        senderInfo.put("ID", senderId.toString());
        senderInfo.put("nickname", "Stayberry");
        senderInfo.put("role", "KURUCU");
        senderInfo.put("isVerified", true);
        when(personRepository.getUserInfoByCookie("cookie-123")).thenReturn(senderInfo);

        Person receiver = new Person();
        receiver.setId(receiverId);
        receiver.setNickname("XEON");
        receiver.setAllowMessages(true);
        receiver.setRole("USER");
        when(personRepository.findByNicknameOrEmail("xeon")).thenReturn(Optional.of(receiver));
        when(messageRepository.isBlocked(senderId, receiverId)).thenReturn(false);

        Message saved = new Message();
        saved.setId(messageId);
        saved.setContent("Selam XEON!");
        saved.setTimestamp(Instant.now());
        when(messageRepository.sendMessage(senderId, receiverId, "Selam XEON!")).thenReturn(saved);

        messageController.sendMessage("cookie-123", Map.of(
                "receiverNickname", "xeon",
                "content", "Selam XEON!"
        ));

        verify(messagingTemplate).convertAndSend(eq("/topic/messages/XEON"), eq(saved));
        verify(messagingTemplate).convertAndSend(eq("/topic/messages/Stayberry"), eq(saved));
        verify(webPushOutboxService).enqueueDirectMessageNotification(messageId, senderId, receiverId, "Selam XEON!");
    }

    @Test
    void websocketSendMessageUsesCanonicalReceiverNicknameTopic() {
        UUID senderId = UUID.randomUUID();
        UUID receiverId = UUID.randomUUID();
        UUID messageId = UUID.randomUUID();

        Person receiver = new Person();
        receiver.setId(receiverId);
        receiver.setNickname("XEON");
        receiver.setAllowMessages(true);
        receiver.setRole("USER");
        when(personRepository.findByNicknameOrEmail("xeon")).thenReturn(Optional.of(receiver));
        when(messageRepository.isBlocked(senderId, receiverId)).thenReturn(false);

        Message saved = new Message();
        saved.setId(messageId);
        saved.setContent("WS selam");
        saved.setTimestamp(Instant.now());
        when(messageRepository.sendMessage(senderId, receiverId, "WS selam")).thenReturn(saved);

        SimpMessageHeaderAccessor accessor = mock(SimpMessageHeaderAccessor.class);
        Map<String, Object> attrs = new HashMap<>();
        attrs.put("userId", senderId.toString());
        attrs.put("nickname", "Stayberry");
        attrs.put("role", "KURUCU");
        attrs.put("isVerified", true);
        when(accessor.getSessionAttributes()).thenReturn(attrs);

        webSocketChatController.sendWebSocketMessage(Map.of(
                "receiverNickname", "xeon",
                "content", "WS selam"
        ), accessor);

        verify(messagingTemplate).convertAndSend(eq("/topic/messages/XEON"), eq(saved));
        verify(webPushOutboxService).enqueueDirectMessageNotification(messageId, senderId, receiverId, "WS selam");
    }
}
