package com.ses.whodatidols.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestTemplate;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class CommentModerationServiceTest {

    private JdbcTemplate jdbcTemplate;
    private BadgeService badgeService;
    private WebPushOutboxService webPushOutboxService;
    private RestTemplate restTemplate;
    private CommentModerationService service;

    @BeforeEach
    void setUp() {
        jdbcTemplate = mock(JdbcTemplate.class);
        badgeService = mock(BadgeService.class);
        webPushOutboxService = mock(WebPushOutboxService.class);
        restTemplate = mock(RestTemplate.class);
        service = new CommentModerationService(jdbcTemplate, badgeService, webPushOutboxService, restTemplate);
        ReflectionTestUtils.setField(service, "apiKey", "test-key");
        ReflectionTestUtils.setField(service, "model", "gemini-3.5-flash-lite");
    }

    @Test
    void preFilterAutoApprovesTrustedStaffAndCatchesSpamFloodProfanity() {
        UUID staffId = UUID.randomUUID();
        when(jdbcTemplate.queryForObject(contains("SELECT Role FROM Person"), eq(String.class), eq(staffId.toString())))
                .thenReturn("KURUCU");

        CommentModerationService.PreFilterResult staffRes = service.evaluatePreFilter(staffId, "Yeni bolum yayinda");
        assertTrue(staffRes.approved());
        assertEquals("TRUSTED_STAFF", staffRes.reason());

        UUID userId = UUID.randomUUID();
        when(jdbcTemplate.queryForObject(contains("SELECT Role FROM Person"), eq(String.class), eq(userId.toString())))
                .thenReturn("USER");
        when(jdbcTemplate.queryForObject(contains("CreatedAt >= DATEADD(SECOND, -60"), eq(Integer.class), eq(userId.toString())))
                .thenReturn(0);
        when(jdbcTemplate.queryForObject(contains("CreatedAt >= DATEADD(MINUTE, -10"), eq(Integer.class), eq(userId.toString()), anyString()))
                .thenReturn(0);

        CommentModerationService.PreFilterResult urlSpam = service.evaluatePreFilter(userId, "Bedava izle https://spamsite.com");
        assertFalse(urlSpam.approved());
        assertEquals("PENDING_REVIEW", urlSpam.status());
        assertEquals("SPAM_OR_AD", urlSpam.reason());

        CommentModerationService.PreFilterResult obfuscatedProfanity = service.evaluatePreFilter(userId, "Bu ne bicim s.i.k gibi son");
        assertFalse(obfuscatedProfanity.approved());
        assertEquals("PENDING_REVIEW", obfuscatedProfanity.status());
        assertEquals("PROFANITY_OR_TOXIC", obfuscatedProfanity.reason());

        when(jdbcTemplate.queryForObject(contains("CreatedAt >= DATEADD(SECOND, -60"), eq(Integer.class), eq(userId.toString())))
                .thenReturn(3);
        CommentModerationService.PreFilterResult floodRes = service.evaluatePreFilter(userId, "Harika bolumdu!");
        assertFalse(floodRes.approved());
        assertEquals("PENDING_REVIEW", floodRes.status());
        assertEquals("SPAM_OR_AD", floodRes.reason());

        when(jdbcTemplate.queryForObject(contains("CreatedAt >= DATEADD(SECOND, -60"), eq(Integer.class), eq(userId.toString())))
                .thenReturn(0);
        CommentModerationService.PreFilterResult cleanRes = service.evaluatePreFilter(userId, "Devamı gelecek mi admin");
        assertFalse(cleanRes.approved());
        assertEquals("PENDING_AI", cleanRes.status());
        assertEquals("ANALYZING", cleanRes.reason());
    }

    @Test
    void batchModerationClassifiesNormalAdminInquiryLowConfidenceAndTrustedUser() {
        UUID cNormal = UUID.randomUUID();
        UUID cAdminQ = UUID.randomUUID();
        UUID cLowConf = UUID.randomUUID();
        UUID cTrusted = UUID.randomUUID();

        UUID uNormal = UUID.randomUUID();
        UUID uTrusted = UUID.randomUUID();
        UUID uAdminQ = UUID.randomUUID();
        UUID uLow = UUID.randomUUID();

        when(jdbcTemplate.update(contains("SET ModerationStatus = 'PENDING_AI'"))).thenReturn(0);
        when(jdbcTemplate.update(contains("UPDATE TOP (10) Comments"), anyString())).thenReturn(4);

        List<Map<String, Object>> claimed = List.of(
                row(cNormal, uNormal, "Harika bir finaldi, cok duygulandim", false, true, 1),
                row(cAdminQ, uAdminQ, "Devamı gelecek mi admin?", false, false, 2),
                row(cLowConf, uLow, "Garip bir sahneydi", false, false, 0),
                row(cTrusted, uTrusted, "Baya iyi basladi", false, false, 12)
        );
        when(jdbcTemplate.queryForList(contains("WHERE c.ModerationStatus = ?"), anyString())).thenReturn(claimed);

        String geminiJsonResponse = """
                {
                  "candidates": [{
                    "content": {
                      "parts": [{
                        "text": "[{\\"id\\":\\"%s\\",\\"action\\":\\"APPROVE\\",\\"category\\":\\"NORMAL\\",\\"confidence\\":0.96,\\"reason\\":\\"Olumlu izleyici tepkisi.\\"},{\\"id\\":\\"%s\\",\\"action\\":\\"HOLD\\",\\"category\\":\\"ADMIN_INQUIRY\\",\\"confidence\\":0.94,\\"reason\\":\\"Admine devam sorusu yoneltiliyor.\\"},{\\"id\\":\\"%s\\",\\"action\\":\\"APPROVE\\",\\"category\\":\\"NORMAL\\",\\"confidence\\":0.72,\\"reason\\":\\"Belirsiz kisa yorum.\\"},{\\"id\\":\\"%s\\",\\"action\\":\\"APPROVE\\",\\"category\\":\\"NORMAL\\",\\"confidence\\":0.80,\\"reason\\":\\"Normal dizi yorumu.\\"}]"
                      }]
                    }
                  }]
                }
                """.formatted(cNormal, cAdminQ, cLowConf, cTrusted);

        when(restTemplate.postForObject(contains("gemini-3.5-flash-lite:generateContent"), any(), eq(String.class)))
                .thenReturn(geminiJsonResponse);

        int processed = service.processPendingAiBatch();
        assertEquals(4, processed);

        verify(jdbcTemplate).update(contains("ModerationStatus = 'AUTO_APPROVED'"), anyString(), eq(0.96), eq(cNormal.toString()));
        verify(webPushOutboxService).enqueueCommentReplyNotification(cNormal);
        verify(badgeService).evaluateUserBadges(uNormal);

        verify(jdbcTemplate).update(contains("ModerationStatus = 'PENDING_REVIEW'"), eq("ADMIN_INQUIRY"), anyString(), eq(0.94), eq(cAdminQ.toString()));
        verify(jdbcTemplate).update(contains("ModerationStatus = 'PENDING_REVIEW'"), eq("LOW_CONFIDENCE"), anyString(), eq(0.72), eq(cLowConf.toString()));

        verify(jdbcTemplate).update(contains("ModerationStatus = 'AUTO_APPROVED'"), anyString(), eq(0.80), eq(cTrusted.toString()));
        verify(badgeService).evaluateUserBadges(uTrusted);
    }

    @Test
    void batchModerationFallsBackToFailSafeOnGeminiTimeoutOrError() {
        UUID cId = UUID.randomUUID();
        UUID uId = UUID.randomUUID();

        when(jdbcTemplate.update(contains("SET ModerationStatus = 'PENDING_AI'"))).thenReturn(0);
        when(jdbcTemplate.update(contains("UPDATE TOP (10) Comments"), anyString())).thenReturn(1);
        when(jdbcTemplate.queryForList(contains("WHERE c.ModerationStatus = ?"), anyString()))
                .thenReturn(List.of(row(cId, uId, "Normal yorum ama API coktu", false, false, 0)));

        when(restTemplate.postForObject(contains("gemini-3.5-flash-lite:generateContent"), any(), eq(String.class)))
                .thenThrow(new RuntimeException("Read timed out"));

        int processed = service.processPendingAiBatch();
        assertEquals(1, processed);

        verify(jdbcTemplate).update(contains("ModerationStatus = 'PENDING_REVIEW'"), eq("FAIL_SAFE"), anyString(), isNull(), eq(cId.toString()));
        verify(badgeService, never()).evaluateUserBadges(any());
    }

    @Test
    void batchModerationRetriesTransientErrorAndIncludesRelaxedSafetySettings() {
        UUID cId = UUID.randomUUID();
        UUID uId = UUID.randomUUID();

        when(jdbcTemplate.update(contains("SET ModerationStatus = 'PENDING_AI'"))).thenReturn(0);
        when(jdbcTemplate.update(contains("UPDATE TOP (10) Comments"), anyString())).thenReturn(1);
        when(jdbcTemplate.queryForList(contains("WHERE c.ModerationStatus = ?"), anyString()))
                .thenReturn(List.of(row(cId, uId, "Harika sahneydi!", false, false, 0)));

        String okResponse = """
                {
                  "candidates": [{
                    "content": {
                      "parts": [{
                        "text": "{\\"id\\":\\"%s\\",\\"action\\":\\"APPROVE\\",\\"category\\":\\"NORMAL\\",\\"confidence\\":0.94,\\"reason\\":\\"Dogal yorum.\\"}"
                      }]
                    }
                  }]
                }
                """.formatted(cId);

        when(restTemplate.postForObject(contains("gemini-3.5-flash-lite:generateContent"), any(), eq(String.class)))
                .thenThrow(new RuntimeException("Temporary 503"))
                .thenReturn(okResponse);

        int processed = service.processPendingAiBatch();
        assertEquals(1, processed);

        verify(restTemplate, times(2)).postForObject(
                contains("gemini-3.5-flash-lite:generateContent"),
                argThat(req -> req != null && req.toString().contains("BLOCK_NONE")),
                eq(String.class));
        verify(jdbcTemplate).update(contains("ModerationStatus = 'AUTO_APPROVED'"), anyString(), eq(0.94), eq(cId.toString()));
    }

    private Map<String, Object> row(UUID id, UUID userId, String text, boolean spoiler, boolean reply, int approvedCount) {
        Map<String, Object> m = new HashMap<>();
        m.put("ID", id.toString());
        m.put("UserId", userId.toString());
        m.put("ContentId", UUID.randomUUID().toString());
        m.put("Nickname", "user_" + approvedCount);
        m.put("Text", text);
        m.put("Spoiler", spoiler);
        m.put("ParentId", reply ? UUID.randomUUID().toString() : null);
        m.put("ApprovedCount", approvedCount);
        return m;
    }
}
