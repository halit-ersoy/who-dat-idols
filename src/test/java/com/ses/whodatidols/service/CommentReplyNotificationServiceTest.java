package com.ses.whodatidols.service;

import com.ses.whodatidols.repository.CommentRepository;
import com.ses.whodatidols.repository.MessageRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class CommentReplyNotificationServiceTest {

    private CommentRepository commentRepository;
    private NotificationService notificationService;
    private WebPushOutboxService webPushOutboxService;
    private SimpMessagingTemplate messagingTemplate;
    private MessageRepository messageRepository;
    private CommentReplyNotificationService service;

    @BeforeEach
    void setUp() {
        commentRepository = mock(CommentRepository.class);
        notificationService = mock(NotificationService.class);
        webPushOutboxService = mock(WebPushOutboxService.class);
        messagingTemplate = mock(SimpMessagingTemplate.class);
        messageRepository = mock(MessageRepository.class);
        service = new CommentReplyNotificationService(
                commentRepository, notificationService, webPushOutboxService, messagingTemplate, messageRepository);
    }

    @Test
    void dispatchesInSiteRealtimeAndWebPushForApprovedReply() {
        UUID replyId = UUID.randomUUID();
        UUID contentId = UUID.randomUUID();
        UUID parentAuthorId = UUID.randomUUID();
        UUID replierId = UUID.randomUUID();

        Map<String, Object> data = new HashMap<>();
        data.put("ParentAuthorId", parentAuthorId.toString());
        data.put("ParentAuthorNickname", "izleyici");
        data.put("ParentBanned", false);
        data.put("ReplierId", replierId.toString());
        data.put("ReplierNickname", "Stayberry");
        data.put("ContentId", contentId.toString());
        data.put("ContentName", "Bad Buddy 1. Sezon 1. Bölüm");
        data.put("ContentSlug", "bad-buddy-1-1");
        data.put("ReplyText", "2. sezon haftaya geliyor!");

        when(commentRepository.getReplyNotificationData(replyId)).thenReturn(data);
        when(messageRepository.isBlocked(replierId, parentAuthorId)).thenReturn(false);

        service.notifyAllChannels(replyId);

        verify(notificationService).createNotification(
                eq("Stayberry yorumunuza yanıt verdi"),
                eq("2. sezon haftaya geliyor!"),
                eq(contentId),
                eq("CommentReply"),
                eq(parentAuthorId),
                eq("bad-buddy-1-1")
        );
        verify(messagingTemplate).convertAndSend(
                eq("/topic/notifications/izleyici"),
                argThat((Object arg) -> arg instanceof Map<?, ?> map
                        && replyId.toString().equals(map.get("commentId"))
                        && "COMMENT_REPLY".equals(map.get("type")))
        );
        verify(webPushOutboxService).enqueueCommentReplyNotification(replyId);
    }

    @Test
    void skipsSelfReplyAndBannedParentForInSiteNotification() {
        UUID replyId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        Map<String, Object> selfReply = new HashMap<>();
        selfReply.put("ParentAuthorId", userId.toString());
        selfReply.put("ParentAuthorNickname", "ayniKisi");
        selfReply.put("ParentBanned", false);
        selfReply.put("ReplierId", userId.toString());
        when(commentRepository.getReplyNotificationData(replyId)).thenReturn(selfReply);

        service.notifyInSiteAndRealtime(replyId);

        verify(notificationService, never()).createNotification(any(), any(), any(), any(), any(), any());
        verify(messagingTemplate, never()).convertAndSend(anyString(), any(Object.class));
    }

    @Test
    void doesNotSendWdiWebSocketAndMarksBldPendingWhenContentIsBl() {
        UUID replyId = UUID.randomUUID();
        UUID contentId = UUID.randomUUID();
        UUID parentAuthorId = UUID.randomUUID();
        UUID replierId = UUID.randomUUID();

        Map<String, Object> blData = new HashMap<>();
        blData.put("ParentAuthorId", parentAuthorId.toString());
        blData.put("ParentAuthorNickname", "blIzleyici");
        blData.put("ParentBanned", false);
        blData.put("ReplierId", replierId.toString());
        blData.put("ReplierNickname", "Stayberry");
        blData.put("ContentId", contentId.toString());
        blData.put("ContentName", "BL Dizi");
        blData.put("ContentSlug", "bl-dizi");
        blData.put("ReplyText", "2. bölüm geliyor");
        blData.put("IsBlContent", 1);

        when(commentRepository.getReplyNotificationData(replyId)).thenReturn(blData);
        when(messageRepository.isBlocked(replierId, parentAuthorId)).thenReturn(false);

        service.notifyAllChannels(replyId);

        verify(notificationService).createNotification(
                eq("Stayberry yorumunuza yanıt verdi"),
                eq("2. bölüm geliyor"),
                eq(contentId),
                eq("CommentReply"),
                eq(parentAuthorId),
                eq("bl-dizi")
        );
        verify(commentRepository).markBldNotifyPending(replyId);
        verify(messagingTemplate, never()).convertAndSend(anyString(), any(Object.class));
    }
}
