package com.ses.whodatidols.service;

import com.ses.whodatidols.model.Person;
import com.ses.whodatidols.repository.AccountLinkRepository;
import com.ses.whodatidols.repository.AccountLinkRepository.AccessLogEntry;
import com.ses.whodatidols.repository.AccountLinkRepository.LinkDecision;
import com.ses.whodatidols.repository.BannedIpRepository;
import com.ses.whodatidols.repository.PersonRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AccountLinkServiceTest {

    private AccountLinkRepository accountLinkRepository;
    private PersonRepository personRepository;
    private BannedIpRepository bannedIpRepository;
    private AccountLinkService service;

    @BeforeEach
    void setUp() {
        accountLinkRepository = Mockito.mock(AccountLinkRepository.class);
        personRepository = Mockito.mock(PersonRepository.class);
        bannedIpRepository = Mockito.mock(BannedIpRepository.class);
        service = new AccountLinkService(accountLinkRepository, personRepository, bannedIpRepository);
    }

    private AccessLogEntry log(UUID id, String nick, String role, boolean banned,
                               String ip, String platform, String uaHash, String deviceToken, Instant lastSeen) {
        return new AccessLogEntry(
                id, nick, nick + "@test.com", nick, role, banned, banned ? "spam" : null, false,
                ip, platform, "LOGIN", uaHash, "Chrome / Windows", deviceToken, lastSeen, lastSeen, 1
        );
    }

    @Test
    void sameIpSameUaAndRecent_scoresHighAndDetectsCrossPlatform() {
        UUID u1 = UUID.randomUUID();
        UUID u2 = UUID.randomUUID();
        Instant now = Instant.now();

        List<AccessLogEntry> logs = List.of(
                log(u1, "userA", "USER", false, "88.100.20.30", "whodatidols", "ua1", "", now),
                log(u2, "userB", "USER", false, "88.100.20.30", "bldizi", "ua1", "", now.minus(2, ChronoUnit.HOURS))
        );

        List<Map<String, Object>> pairs = service.evaluateAllPairs(logs, Map.of());
        assertEquals(1, pairs.size());
        Map<String, Object> pair = pairs.get(0);
        assertEquals("HIGH", pair.get("riskLevel"));
        assertTrue((int) pair.get("score") >= 80);
        @SuppressWarnings("unchecked")
        List<String> reasons = (List<String>) pair.get("reasons");
        assertTrue(reasons.stream().anyMatch(r -> r.contains("Ortak IP")));
        assertTrue(reasons.stream().anyMatch(r -> r.contains("WDI + BLDizi")));
        assertEquals(false, pair.get("cgnatWarning"));
    }

    @Test
    void sameDeviceTokenAcrossDifferentIps_scoresHigh() {
        UUID u1 = UUID.randomUUID();
        UUID u2 = UUID.randomUUID();
        Instant now = Instant.now();

        List<AccessLogEntry> logs = List.of(
                log(u1, "main", "USER", true, "1.2.3.4", "whodatidols", "ua1", "dev-abc", now),
                log(u2, "alt", "USER", false, "5.6.7.8", "whodatidols", "ua2", "dev-abc", now.minus(1, ChronoUnit.DAYS))
        );

        List<Map<String, Object>> pairs = service.evaluateAllPairs(logs, Map.of());
        assertEquals(1, pairs.size());
        assertEquals("HIGH", pairs.get(0).get("riskLevel"));
        assertEquals(true, pairs.get(0).get("sameDevice"));
        assertEquals(true, pairs.get(0).get("hasBannedAndActive"));
    }

    @Test
    void highDensitySharedIp_marksCgnatWarning() {
        Instant now = Instant.now();
        List<AccessLogEntry> logs = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            logs.add(log(UUID.randomUUID(), "u" + i, "USER", false,
                    "185.10.20.30", "whodatidols", "ua" + i, "", now.minus(10, ChronoUnit.DAYS)));
        }

        List<Map<String, Object>> pairs = service.evaluateAllPairs(logs, Map.of());
        assertEquals(15, pairs.size()); // C(6,2) = 15
        assertEquals(true, pairs.get(0).get("cgnatWarning"));
        assertEquals("LOW", pairs.get(0).get("riskLevel"));
    }

    @Test
    void loopbackIpsAreIgnoredFromLinking() {
        Instant now = Instant.now();
        List<AccessLogEntry> logs = List.of(
                log(UUID.randomUUID(), "a", "USER", false, "127.0.0.1", "whodatidols", "ua1", "", now),
                log(UUID.randomUUID(), "b", "USER", false, "127.0.0.1", "whodatidols", "ua1", "", now)
        );

        assertTrue(service.evaluateAllPairs(logs, Map.of()).isEmpty());
    }

    @Test
    void dismissedPairsAreHiddenByDefaultAndBannedLinkedSortsFirst() {
        UUID banned = UUID.randomUUID();
        UUID activeAlt = UUID.randomUUID();
        UUID dismissedA = UUID.randomUUID();
        UUID dismissedB = UUID.randomUUID();
        Instant now = Instant.now();

        List<AccessLogEntry> logs = List.of(
                log(banned, "bannedUser", "USER", true, "9.9.9.9", "whodatidols", "ua1", "", now),
                log(activeAlt, "altUser", "USER", false, "9.9.9.9", "whodatidols", "ua2", "", now),
                log(dismissedA, "bro1", "USER", false, "7.7.7.7", "whodatidols", "ua3", "dev-same", now),
                log(dismissedB, "bro2", "USER", false, "7.7.7.7", "whodatidols", "ua3", "dev-same", now)
        );

        String dismissedKey = AccountLinkRepository.pairKey(dismissedA, dismissedB);
        Map<String, LinkDecision> decisions = Map.of(
                dismissedKey, new LinkDecision(dismissedA, dismissedB, "DISMISSED", "Kardeşler", "admin", now)
        );

        when(accountLinkRepository.findAllAccessLogs(anyInt())).thenReturn(logs);
        when(accountLinkRepository.findAllDecisions()).thenReturn(decisions);

        Map<String, Object> report = service.getPairsReport("ALL", false, false, "");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> pairs = (List<Map<String, Object>>) report.get("pairs");
        assertEquals(1, pairs.size());
        assertEquals(true, pairs.get(0).get("hasBannedAndActive"));

        @SuppressWarnings("unchecked")
        Map<String, Object> summary = (Map<String, Object>) report.get("summary");
        assertEquals(1L, summary.get("bannedWithActiveLinked"));
    }

    @Test
    void banLinkedAccounts_protectsStaffRolesFromCollateralBan() {
        UUID primary = UUID.randomUUID();
        UUID regularAlt = UUID.randomUUID();
        UUID staff = UUID.randomUUID();

        Person pPrimary = new Person();
        pPrimary.setId(primary);
        pPrimary.setNickname("badguy");
        pPrimary.setRole("USER");

        Person pAlt = new Person();
        pAlt.setId(regularAlt);
        pAlt.setNickname("badguy_alt");
        pAlt.setRole("USER");

        Person pStaff = new Person();
        pStaff.setId(staff);
        pStaff.setNickname("kurucu_test");
        pStaff.setRole("KURUCU");

        when(personRepository.findAllUsers()).thenReturn(List.of(pPrimary, pAlt, pStaff));

        Map<String, Object> result = service.banLinkedAccounts(
                List.of(regularAlt, staff), primary, "Spam", true, List.of("88.10.20.30", "127.0.0.1"));

        verify(personRepository).toggleUserBanStatus(primary, true, "Spam");
        verify(personRepository).toggleUserBanStatus(regularAlt, true, "Spam");
        verify(personRepository, never()).toggleUserBanStatus(eq(staff), anyBoolean(), anyString());
        verify(bannedIpRepository).save("88.10.20.30", "İlişkili hesap yasağı: Spam");
        verify(bannedIpRepository, never()).save(eq("127.0.0.1"), anyString());

        @SuppressWarnings("unchecked")
        List<Map<String, String>> skipped = (List<Map<String, String>>) result.get("skipped");
        assertEquals(1, skipped.size());
        assertEquals("kurucu_test", skipped.get(0).get("nickname"));
    }
}
