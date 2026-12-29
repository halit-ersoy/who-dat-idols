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
        protected void dispatchNotify(String level, String title, String message, String groupAlias) {
            sent.add(new String[]{level, title, message, groupAlias});
        }
    }

    @Test
    void sendsAiSummarizedCommentWithoutVerbatimRawText() {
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
                "Kullanıcı 3. bölümdeki altyazı kaymasının düzeltilmesini talep ediyor."
        );

        String rawComment = "Admin merhaba bu cok gizli ham metin 12345 ne zaman duzeltilir?";
        svc.handleCommentAlert(uid, null, null, rawComment);

        assertEquals(1, svc.sent.size());
        assertEquals("INFO", svc.sent.get(0)[0]);
        assertEquals("Admine Yorum Geldi", svc.sent.get(0)[1]);
        assertTrue(svc.sent.get(0)[2].contains("Ayse"));
        assertTrue(svc.sent.get(0)[2].contains("Altyazı Sorunu"));
        assertFalse(svc.sent.get(0)[2].contains("12345"));
        assertEquals("ekip", svc.sent.get(0)[3]);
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
    void userReportUsesSafeFallbackWhenAiUnavailable() {
        UUID repId = UUID.randomUUID();
        Person reporter = new Person();
        reporter.setId(repId);
        reporter.setNickname("Zeynep");
        reporter.setRole("USER");

        PersonRepository personRepo = mock(PersonRepository.class);
        when(personRepo.findById(repId)).thenReturn(Optional.of(reporter));

        RecordingAlertService svc = new RecordingAlertService(personRepo, null);
        svc.nextAi = null;

        svc.handleUserReportAlert(repId, "BadUser", "Taciz", "secret-raw-abuse-text-999");

        assertEquals(1, svc.sent.size());
        assertEquals("WARNING", svc.sent.get(0)[0]);
        assertTrue(svc.sent.get(0)[2].contains("Zeynep"));
        assertTrue(svc.sent.get(0)[2].contains("BadUser"));
        assertFalse(svc.sent.get(0)[2].contains("secret-raw-abuse-text-999"));
        assertEquals("ekip", svc.sent.get(0)[3]);
    }
}
