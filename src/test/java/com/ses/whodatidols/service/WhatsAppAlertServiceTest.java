package com.ses.whodatidols.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ses.whodatidols.model.Person;
import com.ses.whodatidols.repository.PersonRepository;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class WhatsAppAlertServiceTest {

    private static class RecordingAlertService extends WhatsAppAlertService {
        final List<String[]> sent = new ArrayList<>();
        AiSummary nextAi;

        RecordingAlertService(PersonRepository personRepository, JdbcTemplate jdbcTemplate) {
            super("http://127.0.0.1:1", "dummy-key", "ekip", "dummy-gemini", "gemini-3.5-flash-lite",
                    personRepository, jdbcTemplate, new ObjectMapper());
        }

        @Override
        protected AiSummary callGeminiJson(String systemPrompt, String userContent) {
            return nextAi;
        }

        @Override
        protected void dispatchGroupMessage(String message, String groupAlias) {
            sent.add(new String[]{message, groupAlias});
        }
    }

    @Test
    void sendsMinimalAiSummarizedCommentWithoutNoisyBoilerplate() {
        UUID uid = UUID.randomUUID();
        Person user = new Person();
        user.setId(uid);
        user.setNickname("Ayse");
        user.setRole("USER");

        PersonRepository personRepo = mock(PersonRepository.class);
        when(personRepo.findById(uid)).thenReturn(Optional.of(user));

        RecordingAlertService svc = new RecordingAlertService(personRepo, null);
        svc.nextAi = new WhatsAppAlertService.AiSummary(
                true,
                "Altyazı Sorunu",
                "3. bölümdeki altyazı kaymasının düzeltilmesi isteniyor."
        );

        svc.handleCommentAlert(uid, null, null, "Admin merhaba bu cok gizli ham metin 12345 ne zaman duzeltilir?");

        assertEquals(1, svc.sent.size());
        String msg = svc.sent.get(0)[0];
        assertEquals("[WDI] Yeni yorum (Ayse)\nİçerik: 3. bölümdeki altyazı kaymasının düzeltilmesi isteniyor.", msg);
        assertFalse(msg.contains("12345"));
        assertFalse(msg.contains("Sunucu:"));
        assertEquals("ekip", svc.sent.get(0)[1]);
    }

    @Test
    void skipsStaffAuthoredAndNormalViewerComments() {
        UUID staffId = UUID.randomUUID();
        Person staff = new Person();
        staff.setId(staffId);
        staff.setNickname("Stayberry");
        staff.setRole("KURUCU");

        UUID viewerId = UUID.randomUUID();
        Person viewer = new Person();
        viewer.setId(viewerId);
        viewer.setNickname("Mehmet");
        viewer.setRole("USER");

        PersonRepository personRepo = mock(PersonRepository.class);
        when(personRepo.findById(staffId)).thenReturn(Optional.of(staff));
        when(personRepo.findById(viewerId)).thenReturn(Optional.of(viewer));

        RecordingAlertService svc = new RecordingAlertService(personRepo, null);
        svc.handleCommentAlert(staffId, null, null, "Admin test sorusu?");
        svc.handleCommentAlert(viewerId, null, null, "Harika bolumdu bayildim");

        assertTrue(svc.sent.isEmpty());
    }

    @Test
    void userReportStripsRawReasonNoteAndUsesMinimalTemplate() {
        UUID repId = UUID.randomUUID();
        Person reporter = new Person();
        reporter.setId(repId);
        reporter.setNickname("Zeynep");
        reporter.setRole("USER");

        PersonRepository personRepo = mock(PersonRepository.class);
        when(personRepo.findById(repId)).thenReturn(Optional.of(reporter));

        RecordingAlertService svc = new RecordingAlertService(personRepo, null);
        svc.nextAi = null;

        svc.handleUserReportAlert(repId, "BadUser", "Uygunsuz İçerik: secret-raw-abuse-text-999", "");

        assertEquals(1, svc.sent.size());
        String msg = svc.sent.get(0)[0];
        assertTrue(msg.startsWith("[WDI] Kullanıcı bildirimi\nZeynep → BadUser:"));
        assertFalse(msg.contains("secret-raw-abuse-text-999"));
        assertEquals("Uygunsuz İçerik", WhatsAppAlertService.extractReasonCategory("Uygunsuz İçerik: secret-raw-abuse-text-999"));
        assertEquals("ekip", svc.sent.get(0)[1]);
    }
}
