package com.ses.whodatidols.controller;

import com.ses.whodatidols.model.Person;
import com.ses.whodatidols.repository.ContentRequestRepository;
import com.ses.whodatidols.repository.MovieRepository;
import com.ses.whodatidols.repository.PersonRepository;
import com.ses.whodatidols.repository.SeriesRepository;
import com.ses.whodatidols.repository.SystemSettingRepository;
import com.ses.whodatidols.service.CustomPageService;
import com.ses.whodatidols.service.DatabaseMaintenanceService;
import com.ses.whodatidols.service.LoginAttemptService;
import com.ses.whodatidols.service.MovieService;
import com.ses.whodatidols.service.SeoService;
import com.ses.whodatidols.service.SeriesService;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AccountDeletionAndRecoveryTest {

    private PersonRepository personRepository;
    private LoginAttemptService loginAttemptService;
    private HttpServletRequest request;
    private HomeController homeController;

    @BeforeEach
    void setUp() {
        personRepository = mock(PersonRepository.class);
        loginAttemptService = mock(LoginAttemptService.class);
        request = mock(HttpServletRequest.class);
        when(request.getRemoteAddr()).thenReturn("127.0.0.1");
        when(loginAttemptService.isBlocked(anyString())).thenReturn(false);

        homeController = new HomeController(
                personRepository,
                mock(MovieService.class),
                mock(SeriesService.class),
                mock(MovieRepository.class),
                mock(SeriesRepository.class),
                mock(SystemSettingRepository.class),
                loginAttemptService,
                request,
                mock(JdbcTemplate.class),
                mock(SeoService.class),
                mock(CustomPageService.class)
        );
    }

    @Test
    void deleteOwnAccountRejectsWrongPasswordAndSucceedsWithCorrectPassword() {
        UUID userId = UUID.randomUUID();
        Person user = new Person("alice", "Alice", "Test", "alice@example.com", "secret123");
        user.setId(userId);
        when(personRepository.findUserIdByCookie("valid-cookie")).thenReturn(userId);
        when(personRepository.findById(userId)).thenReturn(Optional.of(user));

        MockHttpServletResponse badResp = new MockHttpServletResponse();
        ResponseEntity<?> wrongPw = homeController.deleteOwnAccount("valid-cookie", Map.of("password", "wrong"), badResp);
        assertEquals(403, wrongPw.getStatusCode().value());
        verify(personRepository, never()).softDeleteAccount(any(), any(), any(), anyInt());

        when(personRepository.softDeleteAccount(userId, "SELF", "Ara veriyorum", PersonRepository.DEFAULT_RECOVERY_GRACE_DAYS))
                .thenReturn(Map.of("success", true, "graceDays", 3, "message", "ok"));

        MockHttpServletResponse okResp = new MockHttpServletResponse();
        ResponseEntity<?> ok = homeController.deleteOwnAccount(
                "valid-cookie",
                Map.of("password", "secret123", "reason", "Ara veriyorum"),
                okResp
        );
        assertEquals(200, ok.getStatusCode().value());
        assertNotNull(okResp.getHeader(HttpHeaders.SET_COOKIE));
        assertTrue(okResp.getHeader(HttpHeaders.SET_COOKIE).contains("Max-Age=0"));
        verify(personRepository).softDeleteAccount(userId, "SELF", "Ara veriyorum", 3);
    }

    @Test
    void loginReturnsRecoveryPromptWithoutIncrementingFailedAttempts() {
        Map<String, Object> recoveryMap = new HashMap<>();
        recoveryMap.put("success", false);
        recoveryMap.put("recoveryRequired", true);
        recoveryMap.put("recoveryToken", UUID.randomUUID().toString());
        recoveryMap.put("remainingSeconds", 250000L);
        recoveryMap.put("nickname", "alice");
        when(personRepository.loginUser("alice", "secret123")).thenReturn(recoveryMap);

        MockHttpServletResponse servletResponse = new MockHttpServletResponse();
        ResponseEntity<?> resp = homeController.loginUser(
                Map.of("usernameOrEmail", "alice", "password", "secret123"),
                servletResponse
        );

        assertEquals(200, resp.getStatusCode().value());
        @SuppressWarnings("unchecked")
        Map<String, Object> body = (Map<String, Object>) resp.getBody();
        assertNotNull(body);
        assertEquals(true, body.get("recoveryRequired"));
        assertEquals(false, body.get("success"));
        verify(loginAttemptService, never()).loginFailed(anyString());
        verify(loginAttemptService).loginSucceeded("127.0.0.1");
    }

    @Test
    void loginReturns403ForExpiredDeletedAccountWithoutBanOrFailedAttempt() {
        Map<String, Object> expiredMap = new HashMap<>();
        expiredMap.put("success", false);
        expiredMap.put("accountDeleted", true);
        expiredMap.put("recoveryRequired", false);
        expiredMap.put("message", "Bu hesabın 3 günlük kurtarma süresi dolmuştur.");
        when(personRepository.loginUser("alice", "secret123")).thenReturn(expiredMap);

        MockHttpServletResponse servletResponse = new MockHttpServletResponse();
        ResponseEntity<?> resp = homeController.loginUser(
                Map.of("usernameOrEmail", "alice", "password", "secret123"),
                servletResponse
        );

        assertEquals(403, resp.getStatusCode().value());
        verify(loginAttemptService, never()).loginFailed(anyString());
    }

    @Test
    void recoverAccountSetsAuthCookieOnSuccessAndRejectsInvalidToken() {
        String token = UUID.randomUUID().toString();
        String newCookie = UUID.randomUUID().toString();
        when(personRepository.recoverAccountByToken(token, "whodatidols"))
                .thenReturn(Map.of("success", true, "nickname", "alice", "cookie", newCookie, "message", "Kurtarıldı"));

        MockHttpServletResponse okResp = new MockHttpServletResponse();
        ResponseEntity<?> resp = homeController.recoverAccount(Map.of("recoveryToken", token), okResp);
        assertEquals(200, resp.getStatusCode().value());
        assertNotNull(okResp.getCookie("wdiAuth"));
        assertEquals(newCookie, okResp.getCookie("wdiAuth").getValue());

        when(personRepository.recoverAccountByToken("bad-token", "whodatidols"))
                .thenReturn(Map.of("success", false, "message", "Geçersiz kurtarma anahtarı."));
        MockHttpServletResponse failResp = new MockHttpServletResponse();
        ResponseEntity<?> bad = homeController.recoverAccount(Map.of("recoveryToken", "bad-token"), failResp);
        assertEquals(400, bad.getStatusCode().value());
        verify(loginAttemptService).loginFailed("127.0.0.1");
    }

    @Test
    void maintenanceServiceFinalizesExpiredDeletedAccounts() {
        ContentRequestRepository reqRepo = mock(ContentRequestRepository.class);
        when(reqRepo.cleanupExpiredCompletedRequests()).thenReturn(0);
        when(personRepository.finalizeExpiredDeletedAccounts()).thenReturn(2);

        DatabaseMaintenanceService svc = new DatabaseMaintenanceService(mock(JdbcTemplate.class), reqRepo, personRepository);
        svc.cleanupExpiredContentRequests();

        verify(personRepository).finalizeExpiredDeletedAccounts();
    }
}
