package com.ses.whodatidols.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ses.whodatidols.model.PushPreferences;
import com.ses.whodatidols.model.PushSubscription;
import com.ses.whodatidols.repository.MessageRepository;
import com.ses.whodatidols.repository.PersonRepository;
import com.ses.whodatidols.repository.PushSubscriptionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CommentReplyWebPushOutboxTest {

    private PushSubscriptionRepository pushSubscriptionRepository;
    private MessageRepository messageRepository;
    private JdbcTemplate jdbcTemplate;
    private ObjectMapper objectMapper;
    private WebPushOutboxService outboxService;

    @BeforeEach
    void setUp() {
        pushSubscriptionRepository = mock(PushSubscriptionRepository.class);
        WebPushClientService webPushClientService = mock(WebPushClientService.class);
        PersonRepository personRepository = mock(PersonRepository.class);
        messageRepository = mock(MessageRepository.class);
        jdbcTemplate = mock(JdbcTemplate.class);
        objectMapper = new ObjectMapper();
        outboxService = new WebPushOutboxService(
                pushSubscriptionRepository,
                webPushClientService,
                personRepository,
                messageRepository,
                jdbcTemplate,
                objectMapper
        );
    }

    @Test
    void enqueueCommentReplyNotificationUsesReplierTitleAndReplyText() throws Exception {
        UUID commentId = UUID.randomUUID();
        UUID replierId = UUID.randomUUID();
        UUID parentUserId = UUID.randomUUID();
        UUID contentId = UUID.randomUUID();
        UUID subId = UUID.randomUUID();

        Map<String, Object> row = new HashMap<>();
        row.put("CommentId", commentId.toString());
        row.put("ReplierId", replierId.toString());
        row.put("CommentApproved", Boolean.TRUE);
        row.put("ContentId", contentId.toString());
        row.put("ReplyText", "Yeni bölüm yarın yayında olacak!");
        row.put("ReplierNickname", "Stayberry");
        row.put("ParentUserId", parentUserId.toString());
        row.put("ParentBanned", Boolean.FALSE);
        row.put("ContentSlug", "empress-of-flames-1-1");

        when(jdbcTemplate.queryForList(anyString(), eq(commentId.toString()))).thenReturn(List.of(row));
        when(messageRepository.isBlocked(replierId, parentUserId)).thenReturn(false);

        PushPreferences prefs = new PushPreferences();
        prefs.setAllowCommentPush(true);
        when(pushSubscriptionRepository.getPreferences(parentUserId)).thenReturn(prefs);

        PushSubscription sub = new PushSubscription();
        sub.setId(subId);
        when(pushSubscriptionRepository.findActiveSubscriptionsByUserId(parentUserId)).thenReturn(List.of(sub));

        outboxService.enqueueCommentReplyNotification(commentId);

        org.mockito.ArgumentCaptor<String> payloadCaptor = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(pushSubscriptionRepository).enqueueOutboxTask(
                eq(subId),
                eq(parentUserId),
                eq("COMMENT_REPLY"),
                eq(commentId.toString()),
                eq(parentUserId + ":COMMENT:" + commentId + ":" + subId),
                payloadCaptor.capture()
        );

        JsonNode json = objectMapper.readTree(payloadCaptor.getValue());
        assertEquals("Stayberry yorumunuza yanıt verdi", json.get("title").asText());
        assertEquals("Yeni bölüm yarın yayında olacak!", json.get("body").asText());
        assertEquals("/empress-of-flames-1-1#comment-" + commentId, json.get("url").asText());
        assertEquals("comment-" + commentId, json.get("tag").asText());
    }
}
