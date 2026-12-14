package com.ses.whodatidols.service;

import com.ses.whodatidols.model.BadgeDefinition;
import com.ses.whodatidols.model.Person;
import com.ses.whodatidols.repository.BadgeRepository;
import com.ses.whodatidols.repository.PersonRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
@SuppressWarnings({"SqlResolve", "SqlNoDataSourceInspection"})
public class BadgeService {

    public static final ZoneId TR_ZONE = ZoneId.of("Europe/Istanbul");
    private static final String CIPHER_ANSWER = "WHODATIDOLS";

    private final BadgeRepository badgeRepository;
    private final PersonRepository personRepository;
    private final JdbcTemplate jdbcTemplate;

    public BadgeService(BadgeRepository badgeRepository,
                        PersonRepository personRepository,
                        JdbcTemplate jdbcTemplate) {
        this.badgeRepository = badgeRepository;
        this.personRepository = personRepository;
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<Map<String, Object>> recordActivityPing(UUID userId) {
        if (userId == null) return Collections.emptyList();

        ZonedDateTime nowTr = ZonedDateTime.now(TR_ZONE);
        LocalDate today = nowTr.toLocalDate();
        int hour = nowTr.getHour();
        boolean isNightHour = hour >= 0 && hour < 5;

        try {
            badgeRepository.recordDailyPing(userId, today, isNightHour);
            if (today.getMonthValue() == 1 && today.getDayOfMonth() == 1) {
                badgeRepository.recordUniqueEvent(userId, "NEW_YEAR_FIRST", today.toString());
            }
            if (today.getMonthValue() == 12 && today.getDayOfMonth() == 31) {
                badgeRepository.recordUniqueEvent(userId, "YEAR_END_GUEST", today.toString());
            }
        } catch (Exception ignored) {}

        evaluateUserBadges(userId);
        return getPendingNotifications(userId);
    }

    public List<Map<String, Object>> recordContentVisitAndEvaluate(UUID userId, UUID contentId, String contentType) {
        if (userId == null || contentId == null) return Collections.emptyList();
        try {
            badgeRepository.recordContentVisit(userId, contentId, contentType);
        } catch (Exception ignored) {}
        evaluateUserBadges(userId);
        return getPendingNotifications(userId);
    }

    public List<Map<String, Object>> recordEpisodeOrMovieWatchAndEvaluate(UUID userId, UUID contentId) {
        if (userId == null || contentId == null) return Collections.emptyList();
        try {
            ZonedDateTime nowTr = ZonedDateTime.now(TR_ZONE);
            int hour = nowTr.getHour();
            // Check if episode watch after 03:00 (03:00 - 05:59)
            Integer isEp = queryInt("SELECT COUNT(*) FROM Episode WHERE ID = ?", contentId.toString());
            if (isEp > 0 && hour >= 3 && hour < 6) {
                badgeRepository.recordUniqueEvent(userId, "ONE_MORE_EPISODE", contentId.toString());
            }
            badgeRepository.recordContentVisit(userId, contentId, isEp > 0 ? "episode" : "movie");
        } catch (Exception ignored) {}

        evaluateUserBadges(userId);
        return getPendingNotifications(userId);
    }

    public Map<String, Object> triggerSecretDoor(UUID userId) {
        if (userId == null) {
            return Map.of("success", false, "message", "Oturum açmanız gerekiyor.");
        }
        badgeRepository.recordUniqueEvent(userId, "SECRET_DOOR", "visited");
        badgeRepository.recordUniqueEvent(userId, "TREASURE_TASK_1", "secret_door");
        evaluateUserBadges(userId);
        return Map.of(
                "success", true,
                "message", "Gizli Kapı keşfedildi!",
                "newlyUnlocked", getPendingNotifications(userId)
        );
    }

    public Map<String, Object> solveCipher(UUID userId, String attempt) {
        if (userId == null) {
            return Map.of("success", false, "message", "Oturum açmanız gerekiyor.");
        }
        String normalized = attempt == null ? "" : attempt.trim().toUpperCase(Locale.ROOT).replaceAll("[\\s\\-?]+", "");
        if (!CIPHER_ANSWER.equals(normalized) && !"WDI2026".equals(normalized) && !"IDOLS".equals(normalized)) {
            return Map.of("success", false, "message", "Şifre yanlış! İpuçlarını tekrar kontrol et.");
        }
        badgeRepository.recordUniqueEvent(userId, "CIPHER_SOLVER", normalized);
        badgeRepository.recordUniqueEvent(userId, "TREASURE_TASK_2", "cipher");
        evaluateUserBadges(userId);
        return Map.of(
                "success", true,
                "message", "Tebrikler! Şifreyi çözdün!",
                "newlyUnlocked", getPendingNotifications(userId)
        );
    }

    public Map<String, Object> claimTreasureStep(UUID userId, String stepKey) {
        if (userId == null) {
            return Map.of("success", false, "message", "Oturum açmanız gerekiyor.");
        }
        String sanitized = (stepKey == null || stepKey.isBlank()) ? "TREASURE_TASK_3" : "TREASURE_TASK_" + stepKey.trim().toUpperCase(Locale.ROOT);
        if (sanitized.length() > 50) sanitized = sanitized.substring(0, 50);
        badgeRepository.recordUniqueEvent(userId, sanitized, "claimed");
        evaluateUserBadges(userId);
        return Map.of(
                "success", true,
                "message", "Gizli hazine adımı tamamlandı!",
                "newlyUnlocked", getPendingNotifications(userId)
        );
    }

    public List<String> evaluateUserBadges(UUID userId) {
        return evaluateUserBadges(userId, "whodatidols");
    }

    public List<String> evaluateUserBadges(UUID userId, String platform) {
        if (userId == null) return Collections.emptyList();
        badgeRepository.ensureSchema();
        boolean bl = isBldiziPlatform(platform);

        Map<String, Integer> progress = computeProgressMap(userId, platform);
        Set<String> unlocked = bl ? badgeRepository.getUnlockedBadgeCodes(userId, "bldizi") : badgeRepository.getUnlockedBadgeCodes(userId);
        Set<String> revoked = bl ? badgeRepository.getRevokedBadgeCodes(userId, "bldizi") : badgeRepository.getRevokedBadgeCodes(userId);
        List<String> newlyUnlocked = new ArrayList<>();

        // Pass 1: Standard & event-based badges (non-meta)
        for (BadgeDefinition def : BadgeCatalog.ALL_BADGES) {
            if (isMetaBadge(def.code())) continue;
            if (revoked.contains(def.code())) continue;
            int current = progress.getOrDefault(def.code(), 0);
            if (current >= def.targetValue() && !unlocked.contains(def.code())) {
                boolean added = bl
                        ? badgeRepository.unlockBadge(userId, def.code(), "bldizi")
                        : badgeRepository.unlockBadge(userId, def.code());
                if (added) {
                    unlocked.add(def.code());
                    newlyUnlocked.add(def.code());
                }
            }
        }

        // Pass 2: Meta badges (collector >= 20, badge_master >= 50, perfect_collection = all common non-special badges)
        int totalUnlockedCount = unlocked.size();
        if (totalUnlockedCount >= 20 && !unlocked.contains("collector") && !revoked.contains("collector")) {
            boolean added = bl
                    ? badgeRepository.unlockBadge(userId, "collector", "bldizi")
                    : badgeRepository.unlockBadge(userId, "collector");
            if (added) {
                unlocked.add("collector");
                newlyUnlocked.add("collector");
                totalUnlockedCount++;
            }
        }
        if (totalUnlockedCount >= 50 && !unlocked.contains("badge_master") && !revoked.contains("badge_master")) {
            boolean added = bl
                    ? badgeRepository.unlockBadge(userId, "badge_master", "bldizi")
                    : badgeRepository.unlockBadge(userId, "badge_master");
            if (added) {
                unlocked.add("badge_master");
                newlyUnlocked.add("badge_master");
            }
        }

        boolean allCommonUnlocked = BadgeCatalog.ALL_BADGES.stream()
                .filter(b -> !b.special() && !"perfect_collection".equals(b.code()))
                .allMatch(b -> unlocked.contains(b.code()));
        if (allCommonUnlocked && !unlocked.contains("perfect_collection") && !revoked.contains("perfect_collection")) {
            boolean added = bl
                    ? badgeRepository.unlockBadge(userId, "perfect_collection", "bldizi")
                    : badgeRepository.unlockBadge(userId, "perfect_collection");
            if (added) {
                unlocked.add("perfect_collection");
                newlyUnlocked.add("perfect_collection");
            }
        }

        return newlyUnlocked;
    }

    public Map<String, Object> getBadgesForProfile(UUID userId) {
        return getBadgesForProfile(userId, "whodatidols");
    }

    public Map<String, Object> getBadgesForProfile(UUID userId, String platform) {
        if (userId == null) {
            return Collections.emptyMap();
        }
        boolean bl = isBldiziPlatform(platform);
        evaluateUserBadges(userId, platform);

        Map<String, Integer> progress = computeProgressMap(userId, platform);
        List<Map<String, Object>> unlockedRows = bl
                ? badgeRepository.getUserBadgesRaw(userId, "bldizi")
                : badgeRepository.getUserBadgesRaw(userId);

        Map<String, Map<String, Object>> unlockedByCode = new HashMap<>();
        for (Map<String, Object> r : unlockedRows) {
            unlockedByCode.put(String.valueOf(r.get("BadgeCode")), r);
        }

        // Update meta badge progress dynamically
        int unlockedCount = unlockedByCode.size();
        progress.put("collector", unlockedCount);
        progress.put("badge_master", unlockedCount);

        long commonTotal = BadgeCatalog.ALL_BADGES.stream()
                .filter(b -> !b.special() && !"perfect_collection".equals(b.code()))
                .count();
        long commonUnlocked = BadgeCatalog.ALL_BADGES.stream()
                .filter(b -> !b.special() && !"perfect_collection".equals(b.code()))
                .filter(b -> unlockedByCode.containsKey(b.code()))
                .count();
        progress.put("perfect_collection", unlockedByCode.containsKey("perfect_collection") ? 1 : (int) ((commonUnlocked * 100) / Math.max(1, commonTotal)));

        List<Map<String, Object>> items = new ArrayList<>();
        List<Map<String, Object>> showcased = new ArrayList<>();

        for (BadgeDefinition def : BadgeCatalog.ALL_BADGES) {
            Map<String, Object> row = unlockedByCode.get(def.code());
            boolean isUnlocked = row != null;
            boolean isShowcased = isUnlocked && (Boolean.TRUE.equals(row.get("IsShowcased"))
                    || (row.get("IsShowcased") instanceof Number n && n.intValue() == 1));

            int target = "perfect_collection".equals(def.code()) && !isUnlocked ? 100 : def.targetValue();
            int current = Math.min(target, progress.getOrDefault(def.code(), isUnlocked ? target : 0));
            if (isUnlocked) current = target;
            int pct = target > 0 ? Math.min(100, Math.round((current * 100.0f) / target)) : (isUnlocked ? 100 : 0);

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("code", def.code());
            item.put("name", def.name());
            item.put("description", (def.secret() && !isUnlocked)
                    ? "Gizli başarım — siteyi keşfederek açabilirsiniz."
                    : def.description());
            item.put("category", def.category());
            item.put("rarity", def.rarity());
            item.put("icon", def.icon());
            item.put("colorHex", def.colorHex());
            item.put("targetValue", target);
            item.put("currentValue", current);
            item.put("progressPercent", pct);
            item.put("unlocked", isUnlocked);
            item.put("showcased", isShowcased);
            item.put("secret", def.secret());
            item.put("special", def.special());

            if (isUnlocked && row.get("UnlockedAt") != null) {
                Object ts = row.get("UnlockedAt");
                if (ts instanceof java.sql.Timestamp t) {
                    item.put("unlockedAt", t.toInstant().toString());
                } else {
                    item.put("unlockedAt", ts.toString());
                }
            } else {
                item.put("unlockedAt", null);
            }

            items.add(item);
            if (isShowcased) {
                showcased.add(item);
            }
        }

        int totalCount = BadgeCatalog.ALL_BADGES.size();
        int completionPercent = totalCount > 0 ? Math.round((unlockedCount * 100.0f) / totalCount) : 0;

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("unlockedCount", unlockedCount);
        result.put("totalCount", totalCount);
        result.put("completionPercent", completionPercent);
        result.put("showcased", showcased);
        result.put("items", items);
        return result;
    }

    public List<Map<String, Object>> getPendingNotifications(UUID userId) {
        if (userId == null) return Collections.emptyList();
        List<Map<String, Object>> rows = badgeRepository.getUnnotifiedBadges(userId);
        List<Map<String, Object>> list = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            String code = String.valueOf(r.get("BadgeCode"));
            BadgeDefinition def = BadgeCatalog.BY_CODE.get(code);
            if (def == null) continue;
            Map<String, Object> dto = new LinkedHashMap<>();
            dto.put("code", def.code());
            dto.put("name", def.name());
            dto.put("description", def.description());
            dto.put("rarity", def.rarity());
            dto.put("icon", def.icon());
            dto.put("colorHex", def.colorHex());
            dto.put("category", def.category());
            list.add(dto);
        }
        return list;
    }

    public void acknowledgeNotifications(UUID userId, List<String> codes) {
        if (userId == null || codes == null || codes.isEmpty()) return;
        badgeRepository.markBadgesNotified(userId, codes);
    }

    public boolean toggleShowcase(UUID userId, String badgeCode) {
        return badgeRepository.toggleShowcaseBadge(userId, badgeCode);
    }

    public Map<String, Object> getCosmeticsForUser(UUID userId, String selectedFrame, String selectedTitle) {
        return getCosmeticsForUser(userId, selectedFrame, selectedTitle, "whodatidols");
    }

    public Map<String, Object> getCosmeticsForUser(UUID userId, String selectedFrame, String selectedTitle, String platform) {
        boolean bl = isBldiziPlatform(platform);
        Set<String> unlocked = userId != null
                ? (bl ? badgeRepository.getUnlockedBadgeCodes(userId, "bldizi") : badgeRepository.getUnlockedBadgeCodes(userId))
                : Collections.emptySet();

        List<Map<String, Object>> framesList = new ArrayList<>();
        String resolvedActiveFrame = null;
        for (ProfileCosmeticCatalog.CosmeticItem item : ProfileCosmeticCatalog.FRAMES) {
            boolean isUnlocked = item.isUnlockedBy(unlocked);
            boolean isSelected = isUnlocked && item.code().equals(selectedFrame);
            if (isSelected) resolvedActiveFrame = item.code();
            framesList.add(mapCosmeticDto(item, isUnlocked, isSelected));
        }

        List<Map<String, Object>> titlesList = new ArrayList<>();
        Map<String, Object> resolvedActiveTitle = null;
        for (ProfileCosmeticCatalog.CosmeticItem item : ProfileCosmeticCatalog.TITLES) {
            boolean isUnlocked = item.isUnlockedBy(unlocked);
            boolean isSelected = isUnlocked && item.code().equals(selectedTitle);
            Map<String, Object> dto = mapCosmeticDto(item, isUnlocked, isSelected);
            if (isSelected) resolvedActiveTitle = dto;
            titlesList.add(dto);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("activeFrame", resolvedActiveFrame);
        result.put("activeTitle", resolvedActiveTitle);
        result.put("frames", framesList);
        result.put("titles", titlesList);
        return result;
    }

    public Map<String, Object> updateUserCosmetics(UUID userId, String frameCode, String titleCode) {
        if (userId == null) {
            throw new IllegalArgumentException("Oturum açmanız gerekiyor.");
        }
        evaluateUserBadges(userId);
        Set<String> unlocked = badgeRepository.getUnlockedBadgeCodes(userId);

        String cleanFrame = (frameCode == null || frameCode.isBlank()) ? null : frameCode.trim();
        String cleanTitle = (titleCode == null || titleCode.isBlank()) ? null : titleCode.trim();

        if (cleanFrame != null) {
            ProfileCosmeticCatalog.CosmeticItem frame = ProfileCosmeticCatalog.FRAME_BY_CODE.get(cleanFrame);
            if (frame == null) {
                throw new IllegalArgumentException("Geçersiz avatar çerçevesi.");
            }
            if (!frame.isUnlockedBy(unlocked)) {
                throw new IllegalStateException("Bu çerçeve için önce " + frame.requirementLabel().replace(" gerekir", "") + ".");
            }
        }

        if (cleanTitle != null) {
            ProfileCosmeticCatalog.CosmeticItem title = ProfileCosmeticCatalog.TITLE_BY_CODE.get(cleanTitle);
            if (title == null) {
                throw new IllegalArgumentException("Geçersiz özel unvan.");
            }
            if (!title.isUnlockedBy(unlocked)) {
                throw new IllegalStateException("Bu unvan için önce " + title.requirementLabel().replace(" gerekir", "") + ".");
            }
        }

        personRepository.updateCosmetics(userId, cleanFrame, cleanTitle);
        return getCosmeticsForUser(userId, cleanFrame, cleanTitle);
    }

    private Map<String, Object> mapCosmeticDto(ProfileCosmeticCatalog.CosmeticItem item, boolean unlocked, boolean selected) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("code", item.code());
        map.put("name", item.name());
        map.put("requirementLabel", item.requirementLabel());
        map.put("colorHex", item.colorHex());
        map.put("unlocked", unlocked);
        map.put("selected", selected);
        return map;
    }

    public Map<String, Integer> computeProgressMap(UUID userId) {
        return computeProgressMap(userId, "whodatidols");
    }

    public Map<String, Integer> computeProgressMap(UUID userId, String platform) {
        Map<String, Integer> p = new HashMap<>();
        String uid = userId.toString();
        boolean bl = isBldiziPlatform(platform);
        String pfx = bl ? "BLDizi_" : "";

        // 1. İlk Adım (registered user)
        Optional<Person> personOpt = personRepository.findById(userId);
        p.put("first_step", personOpt.isPresent() ? 1 : 0);

        // 3. Kıdemli Üye (1 year membership)
        int membershipDays = 0;
        if (personOpt.isPresent() && personOpt.get().getCreatedAt() != null) {
            membershipDays = (int) Math.max(0, ChronoUnit.DAYS.between(personOpt.get().getCreatedAt(), Instant.now()));
        }
        p.put("veteran_member", membershipDays);

        // Daily activity metrics
        int activeDays = queryInt("SELECT COUNT(*) FROM " + pfx + "UserDailyActivity WHERE UserId = ?", uid);
        int nightDays = queryInt("SELECT COUNT(*) FROM " + pfx + "UserDailyActivity WHERE UserId = ? AND HasNightActivity = 1", uid);
        int maxDailySlots = queryInt("SELECT COALESCE(MAX(VisitSlots), 0) FROM " + pfx + "UserDailyActivity WHERE UserId = ?", uid);
        int distinctMonths = queryInt("SELECT COUNT(DISTINCT FORMAT(ActivityDate, 'yyyy-MM')) FROM " + pfx + "UserDailyActivity WHERE UserId = ?", uid);

        p.put("loyal_member", activeDays);
        p.put("night_owl", nightDays);
        p.put("im_here", maxDailySlots);
        p.put("like_clockwork", distinctMonths);

        // Comments metrics (platform-scoped)
        String commentCondition = bl ? """
                (
                    EXISTS (SELECT 1 FROM Movie m WHERE m.ID = c.ContentId AND (m.MovieType IN ('BL', 'GL') OR m.isBl = 1 OR EXISTS (SELECT 1 FROM MovieCategories mc WHERE mc.MovieID = m.ID AND mc.CategoryID IN (52, 63))))
                    OR EXISTS (SELECT 1 FROM Series s WHERE s.ID = c.ContentId AND (s.SeriesType IN ('BL', 'GL') OR s.isBl = 1 OR EXISTS (SELECT 1 FROM SeriesCategories sc WHERE sc.SeriesID = s.ID AND sc.CategoryID IN (52, 63))))
                    OR EXISTS (SELECT 1 FROM Episode e JOIN Series s_ep ON e.SeriesId = s_ep.ID WHERE e.ID = c.ContentId AND (s_ep.SeriesType IN ('BL', 'GL') OR s_ep.isBl = 1 OR EXISTS (SELECT 1 FROM SeriesCategories sc WHERE sc.SeriesID = s_ep.ID AND sc.CategoryID IN (52, 63))))
                    OR EXISTS (SELECT 1 FROM Upcoming u WHERE u.ID = c.ContentId AND (u.isBl = 1 OR u.Genre IN ('BL', 'GL')))
                )
                """ : """
                (
                    EXISTS (SELECT 1 FROM Movie m WHERE m.ID = c.ContentId AND (m.isBl = 0 OR m.isBl IS NULL))
                    OR EXISTS (SELECT 1 FROM Series s WHERE s.ID = c.ContentId AND (s.isBl = 0 OR s.isBl IS NULL))
                    OR EXISTS (SELECT 1 FROM Episode e JOIN Series s_ep ON e.SeriesId = s_ep.ID WHERE e.ID = c.ContentId AND (s_ep.isBl = 0 OR s_ep.isBl IS NULL))
                    OR EXISTS (SELECT 1 FROM Upcoming u WHERE u.ID = c.ContentId AND (u.isBl = 0 OR u.isBl IS NULL))
                )
                """;

        int totalComments = queryInt("SELECT COUNT(*) FROM Comments c WHERE c.UserId = ? AND " + commentCondition, uid);
        int totalLikesReceived = queryInt("SELECT COALESCE(SUM(c.LikeCount), 0) FROM Comments c WHERE c.UserId = ? AND " + commentCondition, uid);
        int spoilerComments = queryInt("SELECT COUNT(*) FROM Comments c WHERE c.UserId = ? AND c.Spoiler = 1 AND " + commentCondition, uid);
        int maxCommentsSameDayDistinctContent = queryInt("""
                SELECT COALESCE(MAX(cnt), 0) FROM (
                    SELECT COUNT(DISTINCT c.ContentId) AS cnt
                    FROM Comments c
                    WHERE c.UserId = ? AND %s
                    GROUP BY CAST(c.CreatedAt AS DATE)
                ) T
                """.formatted(commentCondition), uid);
        int likedCommentsCount = queryInt("""
                SELECT COUNT(DISTINCT cl.CommentId)
                FROM CommentLikes cl
                JOIN Comments c ON cl.CommentId = c.ID
                WHERE cl.UserId = ? AND %s
                """.formatted(commentCondition), uid);

        p.put("comment_master", totalComments);
        p.put("legend_contributor", totalComments);
        p.put("beloved_member", totalLikesReceived);
        p.put("spoiler_hunter", spoilerComments);
        p.put("fast_fingers", maxCommentsSameDayDistinctContent);
        p.put("keyboard_monster", likedCommentsCount);

        // Content visit & discovery metrics
        int distinctContentVisits = queryInt("SELECT COUNT(DISTINCT ContentId) FROM " + pfx + "UserContentVisit WHERE UserId = ?", uid);
        int maxSameContentVisits = queryInt("SELECT COALESCE(MAX(VisitCount), 0) FROM " + pfx + "UserContentVisit WHERE UserId = ?", uid);
        int distinctWatchedOrVisited = queryInt("""
                SELECT COUNT(DISTINCT ContentId) FROM (
                    SELECT ContentId FROM %sUserContentVisit WHERE UserId = ?
                    UNION
                    SELECT ContentId FROM %sUserWatchHistory WHERE UserID = ?
                ) X
                """.formatted(pfx, pfx), uid, uid);

        p.put("curious_eyes", maxSameContentVisits);
        p.put("died_of_curiosity", distinctContentVisits);
        p.put("content_explorer", distinctWatchedOrVisited);

        // Silent follower: 30+ active days, 0 comments, has explored content
        p.put("silent_follower", (totalComments == 0 && distinctWatchedOrVisited > 0) ? activeDays : 0);

        // 7 consecutive days exploring different content each day
        p.put("mysterious_member", computeMaxDailyExplorationStreak(userId, platform));

        // Favorites (UserLists + UserListItems)
        int favoriteItems = queryInt("""
                SELECT COUNT(DISTINCT I.VideoID)
                FROM %sUserListItems I
                JOIN %sUserLists L ON I.ListID = L.ID
                WHERE L.UserID = ?
                """.formatted(pfx, pfx), uid);
        p.put("heart_hunter", favoriteItems);
        p.put("too_many_favorites", favoriteItems);

        // Watch history (episodes, marathoner, dropper)
        int episodesWatched = queryInt("SELECT COUNT(*) FROM " + pfx + "UserWatchHistory WHERE UserID = ? AND ContentType = 'episode'", uid);
        int maxEpisodesOneDay = queryInt("""
                SELECT COALESCE(MAX(cnt), 0) FROM (
                    SELECT COUNT(*) AS cnt
                    FROM %sUserWatchHistory
                    WHERE UserID = ? AND ContentType = 'episode'
                    GROUP BY CAST(WatchedAt AS DATE)
                ) T
                """.formatted(pfx), uid);
        int droppedSeriesCount = queryInt("""
                SELECT COUNT(*) FROM (
                    SELECT E.SeriesId
                    FROM %sUserWatchHistory H
                    JOIN Episode E ON H.ContentId = E.ID AND H.ContentType = 'episode'
                    WHERE H.UserID = ?
                    GROUP BY E.SeriesId
                    HAVING COUNT(DISTINCT E.ID) < (SELECT COUNT(*) FROM Episode E2 WHERE E2.SeriesId = E.SeriesId)
                       AND DATEDIFF(DAY, MAX(H.WatchedAt), GETDATE()) >= 7
                ) D
                """.formatted(pfx), uid);

        p.put("episode_hunter", episodesWatched);
        p.put("marathoner", maxEpisodesOneDay);
        p.put("dropper", droppedSeriesCount);

        // Social butterfly (10 different users interacted with via DM, comment replies, or comment likes)
        int socialInteractions = queryInt("""
                SELECT COUNT(DISTINCT OtherUser) FROM (
                    SELECT ReceiverID AS OtherUser FROM UserMessages WHERE SenderID = ?
                    UNION
                    SELECT SenderID AS OtherUser FROM UserMessages WHERE ReceiverID = ?
                    UNION
                    SELECT parent.UserId AS OtherUser
                    FROM Comments reply
                    JOIN Comments parent ON reply.ParentId = parent.ID
                    WHERE reply.UserId = ? AND parent.UserId IS NOT NULL
                      AND EXISTS (SELECT 1 FROM Comments c WHERE c.ID = reply.ID AND %s)
                    UNION
                    SELECT c.UserId AS OtherUser
                    FROM CommentLikes cl
                    JOIN Comments c ON cl.CommentId = c.ID
                    WHERE cl.UserId = ? AND c.UserId IS NOT NULL AND %s
                ) S
                WHERE OtherUser != ?
                """.formatted(commentCondition, commentCondition), uid, uid, uid, uid, uid);
        p.put("social_butterfly", socialInteractions);

        // Content requests & Series ratings
        String reqFilter = bl
                ? "(IsBl = 1 OR LOWER(COALESCE(Platform, '')) = 'bldizi')"
                : "(IsBl = 0 OR IsBl IS NULL) AND (LOWER(COALESCE(Platform, 'whodatidols')) = 'whodatidols')";
        int requestsCount = queryInt("SELECT COUNT(*) FROM ContentRequest WHERE UserId = ? AND " + reqFilter, uid);
        int ratedSeriesCount = queryInt("SELECT COUNT(DISTINCT SeriesId) FROM " + pfx + "SeriesRating WHERE UserId = ?", uid);
        p.put("request_hunter", requestsCount);
        p.put("reviewer", ratedSeriesCount);

        // Event-driven / Secret / Special badges
        p.put("first_discovery", hasPlatformEvent(userId, "FIRST_DISCOVERY", bl) ? 1 : 0);
        p.put("one_more_episode", hasPlatformEvent(userId, "ONE_MORE_EPISODE", bl) ? 1 : 0);
        p.put("secret_door", hasPlatformEvent(userId, "SECRET_DOOR", bl) ? 1 : 0);
        p.put("cipher_solver", hasPlatformEvent(userId, "CIPHER_SOLVER", bl) ? 1 : 0);
        int treasureEvents = bl
                ? badgeRepository.countEventsByPrefix(userId, "TREASURE_TASK_", "bldizi")
                : badgeRepository.countEventsByPrefix(userId, "TREASURE_TASK_");
        p.put("treasure_hunter", treasureEvents
                + (personOpt.isPresent() && personOpt.get().getBio() != null && !personOpt.get().getBio().isBlank() ? 1 : 0));
        p.put("lucky_star", hasPlatformEvent(userId, "LUCKY_STAR", bl) ? 1 : 0);
        p.put("founders_favorite", hasPlatformEvent(userId, "FOUNDERS_FAVORITE", bl) ? 1 : 0);

        boolean hasJan1 = hasPlatformEvent(userId, "NEW_YEAR_FIRST", bl)
                || queryInt("SELECT COUNT(*) FROM " + pfx + "UserDailyActivity WHERE UserId = ? AND MONTH(ActivityDate) = 1 AND DAY(ActivityDate) = 1", uid) > 0;
        boolean hasDec31 = hasPlatformEvent(userId, "YEAR_END_GUEST", bl)
                || queryInt("SELECT COUNT(*) FROM " + pfx + "UserDailyActivity WHERE UserId = ? AND MONTH(ActivityDate) = 12 AND DAY(ActivityDate) = 31", uid) > 0;
        p.put("new_year_first", hasJan1 ? 1 : 0);
        p.put("year_end_guest", hasDec31 ? 1 : 0);

        return p;
    }

    private boolean hasPlatformEvent(UUID userId, String key, boolean bl) {
        return bl ? badgeRepository.hasEvent(userId, key, "bldizi") : badgeRepository.hasEvent(userId, key);
    }

    private boolean isBldiziPlatform(String platform) {
        return platform != null && ("bldizi".equalsIgnoreCase(platform.trim()) || "bl".equalsIgnoreCase(platform.trim()));
    }

    private int computeMaxDailyExplorationStreak(UUID userId, String platform) {
        String visitTbl = isBldiziPlatform(platform) ? "BLDizi_UserContentVisit" : "UserContentVisit";
        try {
            List<LocalDate> dates = jdbcTemplate.query("""
                    SELECT DISTINCT CAST(FirstVisitedAt AS DATE) AS VisitDate
                    FROM %s
                    WHERE UserId = ?
                    ORDER BY VisitDate ASC
                    """.formatted(visitTbl), (rs, rowNum) -> rs.getDate("VisitDate").toLocalDate(), userId.toString());

            if (dates.isEmpty()) return 0;
            int maxStreak = 1;
            int current = 1;
            for (int i = 1; i < dates.size(); i++) {
                if (dates.get(i - 1).plusDays(1).equals(dates.get(i))) {
                    current++;
                    maxStreak = Math.max(maxStreak, current);
                } else if (!dates.get(i - 1).equals(dates.get(i))) {
                    current = 1;
                }
            }
            return maxStreak;
        } catch (Exception e) {
            return 0;
        }
    }

    private int queryInt(String sql, Object... args) {
        try {
            Integer val = jdbcTemplate.queryForObject(sql, Integer.class, args);
            return val != null ? val : 0;
        } catch (Exception e) {
            return 0;
        }
    }

    private boolean isMetaBadge(String code) {
        return "collector".equals(code) || "badge_master".equals(code) || "perfect_collection".equals(code);
    }

    public boolean adminGrantBadge(UUID userId, String badgeCode) {
        return adminGrantBadge(userId, badgeCode, "whodatidols");
    }

    public boolean adminGrantBadge(UUID userId, String badgeCode, String platform) {
        if (userId == null || badgeCode == null || !BadgeCatalog.BY_CODE.containsKey(badgeCode)) {
            throw new IllegalArgumentException("Geçersiz rozet kodu veya kullanıcı.");
        }
        boolean bl = isBldiziPlatform(platform);
        boolean granted = bl
                ? badgeRepository.adminGrantBadge(userId, badgeCode, "bldizi")
                : badgeRepository.adminGrantBadge(userId, badgeCode);
        evaluateUserBadges(userId, platform);
        return granted;
    }

    public boolean adminRevokeBadge(UUID userId, String badgeCode) {
        return adminRevokeBadge(userId, badgeCode, "whodatidols");
    }

    public boolean adminRevokeBadge(UUID userId, String badgeCode, String platform) {
        if (userId == null || badgeCode == null || !BadgeCatalog.BY_CODE.containsKey(badgeCode)) {
            throw new IllegalArgumentException("Geçersiz rozet kodu veya kullanıcı.");
        }
        return isBldiziPlatform(platform)
                ? badgeRepository.adminRevokeBadge(userId, badgeCode, "bldizi")
                : badgeRepository.adminRevokeBadge(userId, badgeCode);
    }

    public Map<String, Object> getAdminUserBadges(UUID userId) {
        return getAdminUserBadges(userId, "whodatidols");
    }

    public Map<String, Object> getAdminUserBadges(UUID userId, String platform) {
        Optional<Person> personOpt = personRepository.findById(userId);
        if (personOpt.isEmpty()) {
            throw new IllegalArgumentException("Kullanıcı bulunamadı.");
        }
        Person p = personOpt.get();
        boolean bl = isBldiziPlatform(platform);
        String normalizedPlatform = bl ? "bldizi" : "whodatidols";
        Map<String, Object> badgesData = getBadgesForProfile(userId, normalizedPlatform);
        Set<String> revokedCodes = bl
                ? badgeRepository.getRevokedBadgeCodes(userId, "bldizi")
                : badgeRepository.getRevokedBadgeCodes(userId);

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) badgesData.getOrDefault("items", Collections.emptyList());
        for (Map<String, Object> item : items) {
            String code = String.valueOf(item.get("code"));
            item.put("revokedByAdmin", revokedCodes.contains(code));
            BadgeDefinition def = BadgeCatalog.BY_CODE.get(code);
            if (def != null && def.secret()) {
                // Admins always see full secret badge description
                item.put("description", def.description());
            }
        }

        Map<String, Object> userSummary = new LinkedHashMap<>();
        userSummary.put("id", p.getId().toString());
        userSummary.put("nickname", p.getNickname());
        userSummary.put("email", p.getEmail());
        userSummary.put("name", p.getName());
        userSummary.put("surname", p.getSurname());
        userSummary.put("role", p.getRole());
        userSummary.put("isVerified", p.isVerified());

        String frameCode = p.getAvatarFrame();
        String titleCode = p.getProfileTitle();
        if (bl) {
            frameCode = null;
            titleCode = null;
            try {
                Map<String, Object> blCos = jdbcTemplate.queryForMap(
                        "SELECT blAvatarFrame, blProfileTitle FROM [Person] WHERE ID = ?", userId.toString());
                frameCode = blCos.get("blAvatarFrame") != null ? String.valueOf(blCos.get("blAvatarFrame")) : null;
                titleCode = blCos.get("blProfileTitle") != null ? String.valueOf(blCos.get("blProfileTitle")) : null;
            } catch (Exception ignored) {}
        }

        Map<String, Object> cosmetics = getCosmeticsForUser(userId, frameCode, titleCode, normalizedPlatform);
        userSummary.put("avatarFrame", cosmetics.get("activeFrame"));
        userSummary.put("profileTitle", cosmetics.get("activeTitle"));

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("success", true);
        res.put("platform", normalizedPlatform);
        res.put("user", userSummary);
        res.put("unlockedCount", badgesData.get("unlockedCount"));
        res.put("totalCount", badgesData.get("totalCount"));
        res.put("completionPercent", badgesData.get("completionPercent"));
        res.put("showcased", badgesData.get("showcased"));
        res.put("revokedCodes", new ArrayList<>(revokedCodes));
        res.put("items", items);
        return res;
    }

    public Map<String, Object> getAdminCatalogStats() {
        Map<String, Integer> aggregate = badgeRepository.getAdminBadgeAggregateStats();
        Map<String, Integer> unlockCounts = badgeRepository.getBadgeUnlockCounts();
        int totalUsers = Math.max(1, aggregate.getOrDefault("totalUsers", 0));

        List<Map<String, Object>> list = new ArrayList<>();
        Map<String, Object> rarest = null;
        int minCount = Integer.MAX_VALUE;

        for (BadgeDefinition def : BadgeCatalog.ALL_BADGES) {
            int cnt = unlockCounts.getOrDefault(def.code(), 0);
            int pct = aggregate.getOrDefault("totalUsers", 0) > 0
                    ? Math.min(100, Math.round((cnt * 100.0f) / totalUsers))
                    : 0;
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("code", def.code());
            entry.put("name", def.name());
            entry.put("description", def.description());
            entry.put("category", def.category());
            entry.put("rarity", def.rarity());
            entry.put("icon", def.icon());
            entry.put("colorHex", def.colorHex());
            entry.put("targetValue", def.targetValue());
            entry.put("secret", def.secret());
            entry.put("special", def.special());
            entry.put("unlockCount", cnt);
            entry.put("unlockPercent", pct);
            list.add(entry);

            if (cnt < minCount) {
                minCount = cnt;
                rarest = entry;
            }
        }

        Map<String, Object> overview = new LinkedHashMap<>();
        overview.put("totalDefinitions", BadgeCatalog.ALL_BADGES.size());
        overview.put("totalAwarded", aggregate.getOrDefault("totalAwarded", 0));
        overview.put("awardedUsersCount", aggregate.getOrDefault("awardedUsersCount", 0));
        overview.put("totalUsers", aggregate.getOrDefault("totalUsers", 0));
        overview.put("rarestBadge", rarest);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("success", true);
        res.put("overview", overview);
        res.put("badges", list);
        return res;
    }
}
