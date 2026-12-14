package com.ses.whodatidols.service;

import com.ses.whodatidols.model.BadgeDefinition;
import com.ses.whodatidols.model.Person;
import com.ses.whodatidols.repository.BadgeRepository;
import com.ses.whodatidols.repository.PersonRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class BadgeServiceTest {

    private BadgeRepository badgeRepository;
    private PersonRepository personRepository;
    private JdbcTemplate jdbcTemplate;
    private BadgeService badgeService;

    @BeforeEach
    void setUp() {
        badgeRepository = mock(BadgeRepository.class);
        personRepository = mock(PersonRepository.class);
        jdbcTemplate = mock(JdbcTemplate.class);
        badgeService = new BadgeService(badgeRepository, personRepository, jdbcTemplate);
    }

    @Test
    void catalogContainsAll37UniqueBadges() {
        assertEquals(37, BadgeCatalog.ALL_BADGES.size());
        Set<String> uniqueCodes = new HashSet<>();
        for (BadgeDefinition b : BadgeCatalog.ALL_BADGES) {
            assertTrue(uniqueCodes.add(b.code()), "Duplicate badge code: " + b.code());
            assertNotNull(b.name());
            assertNotNull(b.description());
        }
    }

    @Test
    void evaluatesAndUnlocksBadgesBasedOnUserMetrics() {
        UUID userId = UUID.randomUUID();
        Person person = new Person();
        person.setId(userId);
        person.setNickname("idol_fan");
        person.setCreatedAt(Instant.now().minus(400, ChronoUnit.DAYS));

        when(personRepository.findById(userId)).thenReturn(Optional.of(person));
        when(badgeRepository.getUnlockedBadgeCodes(userId)).thenReturn(new HashSet<>());
        when(badgeRepository.unlockBadge(eq(userId), anyString())).thenReturn(true);

        // Return high metric counts for queries
        when(jdbcTemplate.queryForObject(anyString(), eq(Integer.class), any(Object[].class))).thenReturn(150);
        when(jdbcTemplate.queryForObject(anyString(), eq(Integer.class), any())).thenReturn(150);

        List<String> unlocked = badgeService.evaluateUserBadges(userId);

        assertTrue(unlocked.contains("first_step"));
        assertTrue(unlocked.contains("veteran_member"));
        assertTrue(unlocked.contains("comment_master"));
        assertTrue(unlocked.contains("beloved_member"));
        assertTrue(unlocked.contains("heart_hunter"));
        assertTrue(unlocked.contains("collector"));
    }

    @Test
    void cipherSolverRejectsWrongAnswersAndUnlocksCorrectAnswer() {
        UUID userId = UUID.randomUUID();
        when(personRepository.findById(userId)).thenReturn(Optional.empty());
        when(badgeRepository.getUnlockedBadgeCodes(userId)).thenReturn(new HashSet<>());
        when(badgeRepository.getUnnotifiedBadges(userId)).thenReturn(Collections.emptyList());

        Map<String, Object> wrong = badgeService.solveCipher(userId, "yanlis");
        assertEquals(false, wrong.get("success"));

        Map<String, Object> right = badgeService.solveCipher(userId, "Who Dat Idols?");
        assertEquals(true, right.get("success"));
        verify(badgeRepository).recordUniqueEvent(userId, "CIPHER_SOLVER", "WHODATIDOLS");
        verify(badgeRepository).recordUniqueEvent(userId, "TREASURE_TASK_2", "cipher");
    }

    @Test
    void enforcesBadgeRequirementsForAvatarFramesAndTitles() {
        UUID userId = UUID.randomUUID();
        when(personRepository.findById(userId)).thenReturn(Optional.empty());
        when(badgeRepository.getUnlockedBadgeCodes(userId)).thenReturn(new HashSet<>(Set.of("first_step")));

        assertThrows(IllegalStateException.class,
                () -> badgeService.updateUserCosmetics(userId, "gold_collector", null));

        Map<String, Object> updated = badgeService.updateUserCosmetics(userId, "neon_rookie", "title_newcomer");
        assertEquals("neon_rookie", updated.get("activeFrame"));
        verify(personRepository).updateCosmetics(userId, "neon_rookie", "title_newcomer");
    }

    @Test
    @SuppressWarnings("unchecked")
    void leavesShowcaseEmptyWhenUserHasNoneSelected() {
        UUID userId = UUID.randomUUID();
        when(personRepository.findById(userId)).thenReturn(Optional.empty());
        when(badgeRepository.getUnlockedBadgeCodes(userId)).thenReturn(new HashSet<>(Set.of("first_step")));
        when(badgeRepository.getUserBadgesRaw(userId)).thenReturn(List.of(
                Map.of("BadgeCode", "first_step", "IsShowcased", false)
        ));

        Map<String, Object> profileBadges = badgeService.getBadgesForProfile(userId);
        List<Map<String, Object>> showcased = (List<Map<String, Object>>) profileBadges.get("showcased");
        assertNotNull(showcased);
        assertTrue(showcased.isEmpty(), "Showcase must remain empty when user has not selected any badges");
    }

    @Test
    void dropperBadgeUsesExplicitDroppedWatchStatusUnion() {
        UUID userId = UUID.randomUUID();
        Person person = new Person();
        person.setId(userId);
        person.setCreatedAt(Instant.now().minus(10, ChronoUnit.DAYS));

        when(personRepository.findById(userId)).thenReturn(Optional.of(person));
        when(badgeRepository.getUnlockedBadgeCodes(userId)).thenReturn(new HashSet<>());
        when(badgeRepository.unlockBadge(eq(userId), anyString())).thenReturn(true);
        when(jdbcTemplate.queryForObject(anyString(), eq(Integer.class), any(Object[].class))).thenReturn(0);
        when(jdbcTemplate.queryForObject(contains("HAVING COUNT(DISTINCT E.ID)"), eq(Integer.class), eq(userId.toString())))
                .thenReturn(11);

        List<String> unlocked = badgeService.evaluateUserBadges(userId);

        assertTrue(unlocked.contains("dropper"));
    }

    @Test
    void adminRevokeSuppressesAutoUnlockAndAdminGrantRestores() {
        UUID userId = UUID.randomUUID();
        Person person = new Person();
        person.setId(userId);
        person.setCreatedAt(Instant.now());

        when(personRepository.findById(userId)).thenReturn(Optional.of(person));
        when(badgeRepository.getUnlockedBadgeCodes(userId)).thenReturn(new HashSet<>());
        when(badgeRepository.getRevokedBadgeCodes(userId)).thenReturn(new HashSet<>(Set.of("first_step")));
        when(jdbcTemplate.queryForObject(anyString(), eq(Integer.class), any(Object[].class))).thenReturn(0);

        List<String> unlocked = badgeService.evaluateUserBadges(userId);
        assertFalse(unlocked.contains("first_step"), "Revoked badge should not auto-unlock");

        when(badgeRepository.adminGrantBadge(userId, "first_step")).thenReturn(true);
        boolean granted = badgeService.adminGrantBadge(userId, "first_step");
        assertTrue(granted);
        verify(badgeRepository).adminGrantBadge(userId, "first_step");
    }

    @Test
    @SuppressWarnings("unchecked")
    void adminBadgeOperationsRouteToBlDiziTablesAndCosmeticsIndependently() {
        UUID userId = UUID.randomUUID();
        Person person = new Person();
        person.setId(userId);
        person.setNickname("blfan");
        person.setRole("USER");
        person.setAvatarFrame("gold_collector");
        person.setCreatedAt(Instant.now());

        when(personRepository.findById(userId)).thenReturn(Optional.of(person));
        when(badgeRepository.getUnlockedBadgeCodes(userId, "bldizi")).thenReturn(new HashSet<>(Set.of("first_step")));
        when(badgeRepository.getRevokedBadgeCodes(userId, "bldizi")).thenReturn(new HashSet<>());
        when(badgeRepository.getUserBadgesRaw(userId, "bldizi")).thenReturn(List.of(
                Map.of("BadgeCode", "first_step", "IsShowcased", false)
        ));
        when(jdbcTemplate.queryForObject(anyString(), eq(Integer.class), any(Object[].class))).thenReturn(0);
        when(jdbcTemplate.queryForMap(contains("blAvatarFrame"), eq(userId.toString()))).thenReturn(Map.of(
                "blAvatarFrame", "neon_rookie",
                "blProfileTitle", "title_newcomer"
        ));
        when(badgeRepository.adminGrantBadge(userId, "lucky_star", "bldizi")).thenReturn(true);
        when(badgeRepository.adminRevokeBadge(userId, "lucky_star", "bldizi")).thenReturn(true);

        assertTrue(badgeService.adminGrantBadge(userId, "lucky_star", "bldizi"));
        assertTrue(badgeService.adminRevokeBadge(userId, "lucky_star", "bldizi"));
        verify(badgeRepository).adminGrantBadge(userId, "lucky_star", "bldizi");
        verify(badgeRepository).adminRevokeBadge(userId, "lucky_star", "bldizi");

        Map<String, Object> adminData = badgeService.getAdminUserBadges(userId, "bldizi");
        assertEquals(true, adminData.get("success"));
        assertEquals("bldizi", adminData.get("platform"));
        Map<String, Object> userMap = (Map<String, Object>) adminData.get("user");
        assertNotNull(userMap);
        assertEquals("neon_rookie", userMap.get("avatarFrame"));
        Map<String, Object> titleMap = (Map<String, Object>) userMap.get("profileTitle");
        assertNotNull(titleMap);
        assertEquals("title_newcomer", titleMap.get("code"));
        verify(badgeRepository, atLeastOnce()).getUnlockedBadgeCodes(userId, "bldizi");
        verify(badgeRepository, atLeastOnce()).getRevokedBadgeCodes(userId, "bldizi");
    }
}
