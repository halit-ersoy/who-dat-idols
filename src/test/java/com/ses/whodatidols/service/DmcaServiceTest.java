package com.ses.whodatidols.service;

import com.ses.whodatidols.model.DmcaNotice;
import com.ses.whodatidols.repository.DmcaNoticeRepository;
import com.ses.whodatidols.repository.SystemSettingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class DmcaServiceTest {

    private DmcaNoticeRepository repository;
    private DmcaParserService parserService;
    private AdminMailService adminMailService;
    private SystemSettingRepository settingRepository;
    private DmcaService dmcaService;

    private static final String SAMPLE_MAIL = """
            Telif hakkıyla korunan içeriklerle ilgili Google'dan bildirim
            https://whodatidols.com/ mülkünün sahibine,
            Lumen: https://lumendatabase.org/notices/104746287
            Söz konusu işlemi yaparken lütfen şu referans kimliğini kullanın: 3-1122000049988-7766554433
            Bu işlemden etkilenen URL'ler şunlardır:
            https://whodatidols.com/Filmler
            İddianın yapıldığı tarih: 5 Ara 2026
            Temsil edilen hak sahibi: Guler Tarım
            İddianın açıklaması: I am Ryan Mitchell reporting unauthorized stand-up comedy video and MP4 downloads under 17 U.S.C. § 512.
            Message type: [WNC-594600]
            """;

    @BeforeEach
    void setUp() {
        repository = mock(DmcaNoticeRepository.class);
        parserService = new DmcaParserService();
        adminMailService = mock(AdminMailService.class);
        settingRepository = mock(SystemSettingRepository.class);
        dmcaService = new DmcaService(repository, parserService, adminMailService, settingRepository);

        when(settingRepository.getValue(anyString())).thenReturn("");
        when(settingRepository.getValue("dmca_legal_name")).thenReturn("Halit Admin");
        when(settingRepository.getValue("dmca_legal_title")).thenReturn("Site Owner");
        when(settingRepository.getValue("dmca_legal_address")).thenReturn("Istanbul, Turkey");
        when(settingRepository.getValue("dmca_legal_phone")).thenReturn("+905550000000");
        when(settingRepository.getValue("dmca_legal_email")).thenReturn("telif@whodatidols.com");
        when(settingRepository.getValue("dmca_legal_country")).thenReturn("Turkey");
        when(settingRepository.getValue("dmca_signature")).thenReturn("/s/ Halit Admin");
    }

    @Test
    void importRawTextPreparesDraftsAndNeverSendsAutomatically() {
        when(repository.existsDuplicate(any(), any(), any(), any())).thenReturn(false);

        Map<String, Object> result = dmcaService.importRawText(SAMPLE_MAIL, "whodatidols");

        assertEquals(Boolean.TRUE, result.get("success"));
        assertEquals(1, result.get("savedCount"));

        @SuppressWarnings("unchecked")
        List<DmcaNotice> savedList = (List<DmcaNotice>) result.get("notices");
        assertNotNull(savedList);
        assertEquals(1, savedList.size());

        DmcaNotice saved = savedList.get(0);
        assertEquals("PENDING_APPROVAL", saved.getApprovalStatus());
        assertNotNull(saved.getPreparedDefenseText());
        assertFalse(saved.getPreparedDefenseText().isBlank());
        assertNotNull(saved.getPreparedEmailSubject());
        assertTrue(saved.getPreparedEmailSubject().contains("3-1122000049988-7766554433"));
        assertNotNull(saved.getPreparedEmailBody());
        assertTrue(saved.getPreparedEmailBody().contains("17 U.S.C. § 512(g)(3)"));

        verify(repository, times(1)).save(any(DmcaNotice.class));
        verify(adminMailService, never()).sendSystemMail(any(), any(), any(), any(), any());
    }

    @Test
    void syncMailboxesPreparesPendingDraftsWithoutSendingMail() {
        when(adminMailService.isAccountConfigured("whodatidols-telif")).thenReturn(true);
        when(adminMailService.isAccountConfigured("bldizi-telif")).thenReturn(false);
        when(adminMailService.getAccountEmail("whodatidols-telif")).thenReturn("telif@whodatidols.com");
        when(adminMailService.getAccountEmail("bldizi-telif")).thenReturn("telif@bldizi.com");
        when(adminMailService.scanRecentDmcaCandidates("whodatidols-telif", 60)).thenReturn(List.of(
                new AdminMailService.ScannedMailMessage(
                        "whodatidols-telif",
                        "telif@whodatidols.com",
                        "INBOX",
                        101L,
                        "Telif bildirimi",
                        "sc-noreply@google.com",
                        new Date(),
                        SAMPLE_MAIL
                )
        ));
        when(repository.existsDuplicate(any(), any(), any(), any())).thenReturn(false);

        Map<String, Object> syncRes = dmcaService.syncMailboxes();

        assertEquals(Boolean.TRUE, syncRes.get("success"));
        assertEquals(1, syncRes.get("savedNotices"));
        verify(repository, times(1)).save(argThat(n ->
                "PENDING_APPROVAL".equals(n.getApprovalStatus())
                        && n.getPreparedDefenseText() != null && !n.getPreparedDefenseText().isBlank()
                        && n.getPreparedEmailBody() != null && !n.getPreparedEmailBody().isBlank()
        ));
        verify(adminMailService, never()).sendSystemMail(any(), any(), any(), any(), any());
    }

    @Test
    void sendEmailCounterNoticeRequiresExplicitApprovalAndSensitiveGuard() {
        UUID id = UUID.randomUUID();
        DmcaNotice sensitiveNotice = new DmcaNotice();
        sensitiveNotice.setId(id);
        sensitiveNotice.setSite("whodatidols");
        sensitiveNotice.setAffectedUrl("https://whodatidols.com/dizi-1-sezon-1-bolum");
        sensitiveNotice.setReferenceId("9-9931000041622-1655726532");
        sensitiveNotice.setRiskLevel("SENSITIVE");
        sensitiveNotice.setApprovalStatus("PENDING_APPROVAL");
        sensitiveNotice.setPreparedEmailSubject("DMCA Counter-Notice - Ref 9-9931000041622-1655726532");
        sensitiveNotice.setPreparedEmailBody("Statutory 512(g) body");

        when(repository.findById(id)).thenReturn(Optional.of(sensitiveNotice));
        when(adminMailService.isAccountConfigured("whodatidols-telif")).thenReturn(true);
        when(adminMailService.getAccountEmail("whodatidols-telif")).thenReturn("telif@whodatidols.com");

        assertThrows(IllegalArgumentException.class, () ->
                dmcaService.sendEmailCounterNotice(id, false, null));
        verify(adminMailService, never()).sendSystemMail(any(), any(), any(), any(), any());

        dmcaService.sendEmailCounterNotice(id, true, "Onaylanmis son metin");
        verify(adminMailService, times(1)).sendSystemMail(
                eq("whodatidols-telif"),
                eq(DmcaService.GOOGLE_DMCA_AGENT_EMAIL),
                eq("telif@whodatidols.com"),
                eq("DMCA Counter-Notice - Ref 9-9931000041622-1655726532"),
                eq("Onaylanmis son metin")
        );
        verify(repository, times(1)).updateAppeal(
                eq(id), eq("APPROVED_EMAIL"), eq("APPEALED"), eq("EMAIL_DMCA_AGENT"), any(), any(), anyString());
    }

    @Test
    void runHealthCheckReportsHealthyWhenAllSystemsPass() {
        when(repository.getStats("ALL")).thenReturn(Map.of("total", 3, "pendingApprovalCount", 2));
        when(adminMailService.testMailboxHealth("whodatidols-telif")).thenReturn(Map.of(
                "configured", true, "imapOk", true, "smtpOk", true, "inboxCount", 5, "spamCount", 0));
        when(adminMailService.testMailboxHealth("bldizi-telif")).thenReturn(Map.of(
                "configured", true, "imapOk", true, "smtpOk", true, "inboxCount", 2, "spamCount", 1));

        Map<String, Object> health = dmcaService.runHealthCheck();

        assertEquals(Boolean.TRUE, health.get("success"));
        assertEquals("HEALTHY", health.get("overallStatus"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> checks = (List<Map<String, Object>>) health.get("checks");
        assertEquals(5, checks.size());
        assertTrue(checks.stream().allMatch(c -> Boolean.TRUE.equals(c.get("ok"))));
    }
}
