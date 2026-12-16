package com.ses.whodatidols.service;

import com.ses.whodatidols.repository.CommentRepository;
import com.ses.whodatidols.repository.MessageRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Dispatches in-site notifications, real-time WebSocket events, and Web Push outbox
 * tasks whenever a reply comment is approved (directly, via AI moderation, or by an admin).
 */
@Service
public class CommentReplyNotificationService {

    private final CommentRepository commentRepository;
    private final NotificationService notificationService;
    private final WebPushOutboxService webPushOutboxService;
    private final SimpMessagingTemplate messagingTemplate;
    private final MessageRepository messageRepository;

    @Autowired
    public CommentReplyNotificationService(
            CommentRepository commentRepository,
            NotificationService notificationService,
            @Autowired(required = false) WebPushOutboxService webPushOutboxService,
            @Autowired(required = false) SimpMessagingTemplate messagingTemplate,
            @Autowired(required = false) MessageRepository messageRepository) {
        this.commentRepository = commentRepository;
        this.notificationService = notificationService;
        this.webPushOutboxService = webPushOutboxService;
        this.messagingTemplate = messagingTemplate;
        this.messageRepository = messageRepository;
    }

    /**
     * Dispatches persistent in-site notification, real-time WebSocket event, and Web Push outbox task.
     */
    public void notifyAllChannels(UUID replyCommentId) {
        notifyInSiteAndRealtime(replyCommentId);
        if (webPushOutboxService != null && replyCommentId != null) {
            webPushOutboxService.enqueueCommentReplyNotification(replyCommentId);
        }
    }

    /**
     * Dispatches only the persistent in-site bell notification and real-time WebSocket event.
     */
    public void notifyInSiteAndRealtime(UUID replyCommentId) {
        if (replyCommentId == null) return;
        try {
            Map<String, Object> data = commentRepository.getReplyNotificationData(replyCommentId);
            if (data == null || data.isEmpty()) return;

            UUID parentAuthorId = parseUuid(data.get("ParentAuthorId"));
            if (parentAuthorId == null) return;

            UUID replierId = parseUuid(data.get("ReplierId"));
            if (parentAuthorId.equals(replierId)) return;

            Object bannedObj = data.get("ParentBanned");
            boolean parentBanned = Boolean.TRUE.equals(bannedObj)
                    || (bannedObj instanceof Number n && n.intValue() == 1);
            if (parentBanned) return;

            if (messageRepository != null && replierId != null && messageRepository.isBlocked(replierId, parentAuthorId)) {
                return;
            }

            String parentNickname = stringOrNull(data.get("ParentAuthorNickname"));
            String replierNickname = stringOrNull(data.get("ReplierNickname"));
            if (replierNickname == null) replierNickname = "Biri";

            String contentName = stringOrNull(data.get("ContentName"));
            String contentSlug = stringOrNull(data.get("ContentSlug"));
            UUID contentId = parseUuid(data.get("ContentId"));
            String replyText = stringOrNull(data.get("ReplyText"));

            String cleanText = replyText != null ? replyText.trim() : "";
            String snippet = cleanText.length() > 80 ? cleanText.substring(0, 77) + "..." : cleanText;
            String title = replierNickname + " yorumunuza yanıt verdi";
            String message = (contentName != null && !contentName.isEmpty() ? "[" + contentName + "] " : "") + snippet;

            if (notificationService != null) {
                notificationService.createNotification(title, message, contentId, "CommentReply", parentAuthorId, contentSlug);
            }

            Object blObj = data.get("IsBlContent");
            boolean isBlContent = Boolean.TRUE.equals(blObj)
                    || (blObj instanceof Number n && n.intValue() == 1);

            if (isBlContent) {
                // Keep WDI WebSocket & WDI Web Push silent for BLD content; mark for BLD scheduler
                commentRepository.markBldNotifyPending(replyCommentId);
                return;
            }

            if (messagingTemplate != null && parentNickname != null && !parentNickname.isBlank()) {
                Map<String, Object> wsPayload = new HashMap<>();
                wsPayload.put("type", "COMMENT_REPLY");
                wsPayload.put("title", title);
                wsPayload.put("message", message);
                wsPayload.put("replierNickname", replierNickname);
                wsPayload.put("contentName", contentName);
                wsPayload.put("contentSlug", contentSlug);
                wsPayload.put("text", snippet);
                wsPayload.put("url", "/" + (contentSlug != null ? contentSlug : contentId) + "#comments");
                messagingTemplate.convertAndSend("/topic/notifications/" + parentNickname, wsPayload);
            }
        } catch (Exception ignored) {
        }
    }

    private UUID parseUuid(Object raw) {
        if (raw == null) return null;
        if (raw instanceof UUID u) return u;
        try {
            return UUID.fromString(raw.toString());
        } catch (Exception e) {
            return null;
        }
    }

    private String stringOrNull(Object raw) {
        if (raw == null) return null;
        String s = raw.toString().trim();
        return s.isEmpty() ? null : s;
    }
}
