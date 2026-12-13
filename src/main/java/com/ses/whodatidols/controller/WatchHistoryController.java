package com.ses.whodatidols.controller;

import com.ses.whodatidols.repository.WatchHistoryRepository;
import com.ses.whodatidols.service.BadgeService;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/history")
@SuppressWarnings({"SqlResolve", "SqlNoDataSourceInspection"})
public class WatchHistoryController {

    private final WatchHistoryRepository watchHistoryRepository;
    private final JdbcTemplate jdbcTemplate;
    private final BadgeService badgeService;

    public WatchHistoryController(WatchHistoryRepository watchHistoryRepository, JdbcTemplate jdbcTemplate, BadgeService badgeService) {
        this.watchHistoryRepository = watchHistoryRepository;
        this.jdbcTemplate = jdbcTemplate;
        this.badgeService = badgeService;
    }

    private UUID resolveUserId(String cookie) {
        if (cookie == null || cookie.isBlank()) {
            return null;
        }
        try {
            try {
                UUID possibleId = UUID.fromString(cookie);
                Integer count = jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM Person WHERE ID = ?", Integer.class, possibleId.toString());
                if (count != null && count > 0) {
                    return possibleId;
                }
            } catch (Exception ignored) {
            }

            String sql = "SELECT [dbo].[ResolveUserIdByCookie](?)";
            String idStr = jdbcTemplate.queryForObject(sql, String.class, UUID.fromString(cookie.trim()));
            return idStr != null ? UUID.fromString(idStr) : null;
        } catch (Exception e) {
            return null;
        }
    }

    @GetMapping
    public ResponseEntity<?> getWatchHistory(
            @CookieValue(name = "wdiAuth", required = false) String cookie) {
        UUID userId = resolveUserId(cookie);
        if (userId == null) {
            return ResponseEntity.status(401).body(Map.of("success", false, "message", "Oturum açınız."));
        }

        List<Map<String, Object>> history = watchHistoryRepository.getUserWatchHistory(userId);
        return ResponseEntity.ok(history);
    }

    @PostMapping("/record")
    public ResponseEntity<?> recordWatch(
            @RequestParam("contentId") UUID contentId,
            @CookieValue(name = "wdiAuth", required = false) String cookie) {
        UUID userId = resolveUserId(cookie);
        if (userId == null) {
            // Unauthenticated user: not an error, just return ok without recording
            return ResponseEntity.ok(Map.of("success", false, "message", "Misafir kullanıcı"));
        }

        watchHistoryRepository.recordWatch(userId, contentId);
        List<Map<String, Object>> newlyUnlocked = badgeService.recordEpisodeOrMovieWatchAndEvaluate(userId, contentId);
        return ResponseEntity.ok(Map.of("success", true, "newlyUnlocked", newlyUnlocked));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> deleteHistoryItem(
            @PathVariable("id") UUID id,
            @CookieValue(name = "wdiAuth", required = false) String cookie) {
        UUID userId = resolveUserId(cookie);
        if (userId == null) {
            return ResponseEntity.status(401).body(Map.of("success", false, "message", "Yetkisiz"));
        }

        boolean deleted = watchHistoryRepository.deleteHistoryItem(userId, id);
        return ResponseEntity.ok(Map.of("success", deleted));
    }

    @DeleteMapping("/clear")
    public ResponseEntity<?> clearWatchHistory(
            @CookieValue(name = "wdiAuth", required = false) String cookie) {
        UUID userId = resolveUserId(cookie);
        if (userId == null) {
            return ResponseEntity.status(401).body(Map.of("success", false, "message", "Yetkisiz"));
        }

        boolean cleared = watchHistoryRepository.clearUserHistory(userId);
        return ResponseEntity.ok(Map.of("success", cleared));
    }
}
