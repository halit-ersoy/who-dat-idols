package com.ses.whodatidols.controller;

import com.ses.whodatidols.service.BadgeService;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/saved")
@SuppressWarnings({"SqlResolve", "SqlNoDataSourceInspection"})
public class SavedController {
    private final JdbcTemplate jdbcTemplate;
    private final BadgeService badgeService;

    public SavedController(JdbcTemplate jdbcTemplate, BadgeService badgeService) {
        this.jdbcTemplate = jdbcTemplate;
        this.badgeService = badgeService;
        ensureSchema();
    }

    private void ensureSchema() {
        try {
            // UserLists Table
            jdbcTemplate.execute("""
                        IF NOT EXISTS (SELECT * FROM sysobjects WHERE name='UserLists' AND xtype='U')
                        BEGIN
                            CREATE TABLE UserLists (\n                                ID UNIQUEIDENTIFIER DEFAULT NEWID() PRIMARY KEY,
                                UserID UNIQUEIDENTIFIER NOT NULL,
                                Name NVARCHAR(255) NOT NULL,
                                CreatedAt DATETIME DEFAULT GETDATE()
                            );
                        END
                    """);

            // UserListItems Table
            jdbcTemplate.execute("""
                        IF NOT EXISTS (SELECT * FROM sysobjects WHERE name='UserListItems' AND xtype='U')
                        BEGIN
                            CREATE TABLE UserListItems (
                                ID UNIQUEIDENTIFIER DEFAULT NEWID() PRIMARY KEY,
                                ListID UNIQUEIDENTIFIER NOT NULL,
                                VideoID UNIQUEIDENTIFIER NOT NULL,
                                VideoType NVARCHAR(50) DEFAULT 'movie',
                                AddedAt DATETIME DEFAULT GETDATE(),
                                FOREIGN KEY (ListID) REFERENCES UserLists(ID) ON DELETE CASCADE
                            );
                        END
                    """);
            // Migration: Convert existing cookie-based UserIDs to permanent Person IDs
            jdbcTemplate.execute("""
                        UPDATE UserLists
                        SET UserID = P.ID
                        FROM UserLists L
                        JOIN Person P ON L.UserID = P.cookie
                        WHERE L.UserID NOT IN (SELECT ID FROM Person)
                    """);
        } catch (Exception e) {
            System.err.println("Error initializing Favorites schema: " + e.getMessage());
        }
    }

    private UUID resolveUserId(String cookie) {
        try {
            if (cookie == null || cookie.isEmpty())
                return null;
            // First check if it's already a valid User ID (for robustness)
            try {
                UUID possibleId = UUID.fromString(cookie);
                Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM Person WHERE ID = ?", Integer.class,
                        possibleId.toString());
                if (count != null && count > 0)
                    return possibleId;
            } catch (Exception e) {
            }

            // Otherwise resolve from cookie via ResolveUserIdByCookie
            String sql = "SELECT [dbo].[ResolveUserIdByCookie](?)";
            String idStr = jdbcTemplate.queryForObject(sql, String.class, UUID.fromString(cookie));
            return idStr != null ? UUID.fromString(idStr) : null;
        } catch (Exception e) {
            return null;
        }
    }

    @GetMapping("/loaded")
    public ResponseEntity<?> getLoadedEpisodes() {
        try {
            List<Map<String, Object>> result = jdbcTemplate.queryForList("EXEC GetUpcoming 'Upcoming', 'whodatidols'");
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            Map<String, Object> error = new HashMap<>();
            error.put("success", false);
            error.put("message", "Error fetching loaded episodes: " + e.getMessage());
            return ResponseEntity.status(500).body(error);
        }
    }

    @GetMapping("/lists")
    public ResponseEntity<?> getLists(
            @CookieValue(value = "wdiAuth", required = false) String cookie) {

        try {
            UUID userId = resolveUserId(cookie);
            if (userId == null) {
                return ResponseEntity.status(401)
                        .body(Map.of("Result", 0, "Message", "User not found or session expired"));
            }
            String sql = """
                    SELECT
                        L.Name as ListName,
                        L.ID as ListID,
                        CASE
                            WHEN COALESCE(M.ID, S.ID, UM.ID, US.ID, U.ID) IS NOT NULL
                                THEN COALESCE(M.ID, S.ID, UM.ID, US.ID, I.VideoID)
                            ELSE NULL
                        END as VideoID,
                        COALESCE(M.name, S.name, UM.name, US.name, U.Name) as VideoName,
                        COALESCE(M.ReleaseYear, YEAR(S.uploadDate), UM.ReleaseYear, YEAR(US.uploadDate), U.ReleaseYear, YEAR(U.[Datetime])) as Year,
                        CASE
                            WHEN I.VideoType = 'movie' OR UM.ID IS NOT NULL THEN (
                                SELECT STRING_AGG(C.Name, ', ')
                                FROM Categories C
                                JOIN MovieCategories MC ON MC.CategoryID = C.ID
                                WHERE MC.MovieID = COALESCE(M.ID, UM.ID)
                            )
                            WHEN I.VideoType = 'series' OR US.ID IS NOT NULL THEN (
                                SELECT STRING_AGG(C.Name, ', ')
                                FROM Categories C
                                JOIN SeriesCategories SC ON SC.CategoryID = C.ID
                                WHERE SC.SeriesID = COALESCE(S.ID, US.ID)
                            )
                            WHEN I.VideoType = 'upcoming' AND U.ID IS NOT NULL THEN
                                COALESCE(NULLIF(U.Categories, ''), CASE WHEN LOWER(COALESCE(U.Type, '')) = 'movie' THEN 'Yakında • Film' ELSE 'Yakında • Dizi' END)
                        END as Category,
                        COALESCE(M.slug, S.slug, UM.slug, US.slug, NULLIF(U.Slug, ''), CAST(U.ID AS NVARCHAR(36))) as slug,
                        CASE
                            WHEN UM.ID IS NOT NULL THEN 'movie'
                            WHEN US.ID IS NOT NULL THEN 'series'
                            ELSE I.VideoType
                        END as Type
                    FROM UserLists L
                    LEFT JOIN UserListItems I ON I.ListID = L.ID
                    LEFT JOIN Movie M ON I.VideoID = M.ID AND I.VideoType = 'movie'
                    LEFT JOIN Series S ON I.VideoID = S.ID AND I.VideoType = 'series'
                    LEFT JOIN Upcoming U ON I.VideoID = U.ID AND I.VideoType = 'upcoming'
                    LEFT JOIN Movie UM ON U.ReferenceId = UM.ID
                    LEFT JOIN Episode UE ON U.ReferenceId = UE.ID
                    LEFT JOIN Series US ON COALESCE(UE.SeriesID, U.ReferenceId) = US.ID
                    WHERE L.UserID = ?
                    ORDER BY L.Name
                    """;

            List<Map<String, Object>> lists = jdbcTemplate.queryForList(sql, userId.toString());
            return ResponseEntity.ok(lists);
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("Result", 0, "Message", "Error: " + e.getMessage()));
        }
    }

    @PostMapping("/create")
    public ResponseEntity<?> createList(
            @RequestParam("title") String title,
            @CookieValue(value = "wdiAuth", required = false) String cookie) {

        try {
            UUID userId = resolveUserId(cookie);
            if (userId == null)
                return ResponseEntity.status(401).build();

            if (title == null || title.isBlank())
                return ResponseEntity.badRequest().body(Map.of("Result", 0, "Message", "Title cannot be empty"));

            // Check if exists
            Integer count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM UserLists WHERE UserID = ? AND Name = ?",
                    Integer.class, userId.toString(), title);

            if (count != null && count > 0) {
                return ResponseEntity.ok(Map.of("Result", 0, "Message", "List already exists"));
            }

            jdbcTemplate.update("INSERT INTO UserLists (UserID, Name) VALUES (?, ?)", userId.toString(), title);
            return ResponseEntity.ok(Map.of("Result", 1, "Message", "List created"));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("Result", 0, "Message", "Error: " + e.getMessage()));
        }
    }

    @PostMapping("/add")
    public ResponseEntity<?> addToList(
            @RequestParam("title") String title,
            @RequestParam("videoId") String videoIdStr,
            @CookieValue(value = "wdiAuth", required = false) String cookie) {

        try {
            UUID userId = resolveUserId(cookie);
            if (userId == null)
                return ResponseEntity.status(401).build();
            UUID videoId;
            try {
                videoId = UUID.fromString(videoIdStr);
            } catch (Exception e) {
                return ResponseEntity.ok(Map.of("Result", 0, "Message", "Geçersiz Video ID."));
            }

            // Get List ID
            List<Map<String, Object>> listRows = jdbcTemplate.queryForList(
                    "SELECT ID FROM UserLists WHERE UserID = ? AND Name = ?",
                    userId.toString(), title);

            if (listRows.isEmpty()) {
                // Return error if list not found (UI should have created it)
                return ResponseEntity.ok(Map.of("Result", 0, "Message", "List not found"));
            }

            // Fix: Handle implicit String return type from JDBC for UNIQUEIDENTIFIER
            Object listIdObj = listRows.get(0).get("ID");
            UUID listId = UUID.fromString(listIdObj.toString());

            ListTarget resolved = resolveListTarget(videoId);
            if (resolved == null) {
                return ResponseEntity.ok(Map.of("Result", 0, "Message", "Video not found"));
            }
            UUID targetId = resolved.targetId();
            String videoType = resolved.videoType();

            // Check if already contains
            Integer already = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM UserListItems WHERE ListID = ? AND VideoID = ?",
                    Integer.class, listId, targetId.toString());

            if (already != null && already > 0)
                return ResponseEntity.ok(Map.of("Result", 1, "Message", "Already in list"));

            jdbcTemplate.update(
                    "INSERT INTO UserListItems (ListID, VideoID, VideoType) VALUES (?, ?, ?)",
                    listId, targetId.toString(), videoType);

            List<Map<String, Object>> newlyUnlocked = Collections.emptyList();
            try {
                badgeService.evaluateUserBadges(userId);
                newlyUnlocked = badgeService.getPendingNotifications(userId);
            } catch (Exception ignored) {}

            return ResponseEntity.ok(Map.of("Result", 1, "Message", "Added to list", "newlyUnlocked", newlyUnlocked));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("Result", 0, "Message", "Error: " + e.getMessage()));
        }
    }

    @PostMapping("/remove")
    public ResponseEntity<?> removeFromList(
            @RequestParam("videoId") String videoIdStr,
            @CookieValue(value = "wdiAuth", required = false) String cookie) {

        try {
            UUID userId = resolveUserId(cookie);
            if (userId == null)
                return ResponseEntity.status(401).build();
            UUID videoId;
            try {
                videoId = UUID.fromString(videoIdStr);
            } catch (Exception e) {
                return ResponseEntity.ok(Map.of("Result", 0, "Message", "Geçersiz Video ID."));
            }
            ListTarget resolved = resolveListTarget(videoId);
            UUID targetId = resolved != null ? resolved.targetId() : videoId;

            // Remove both direct ID and resolved ID (handles Upcoming -> Movie/Series transitions cleanly)
            jdbcTemplate.update("""
                    DELETE FROM UserListItems
                    WHERE (VideoID = ? OR VideoID = ?)
                      AND ListID IN (SELECT ID FROM UserLists WHERE UserID = ?)
                    """, videoId.toString(), targetId.toString(), userId.toString());

            return ResponseEntity.ok(Map.of("Result", 1, "Message", "Removed from lists"));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("Result", 0, "Message", "Error: " + e.getMessage()));
        }
    }

    private record ListTarget(UUID targetId, String videoType) {}

    private ListTarget resolveListTarget(UUID videoId) {
        Integer existMovie = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM Movie WHERE ID = ?", Integer.class, videoId.toString());
        if (existMovie != null && existMovie > 0) {
            return new ListTarget(videoId, "movie");
        }

        Integer existSeries = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM Series WHERE ID = ?", Integer.class, videoId.toString());
        if (existSeries != null && existSeries > 0) {
            return new ListTarget(videoId, "series");
        }

        try {
            String seriesIdStr = jdbcTemplate.queryForObject(
                    "SELECT SeriesID FROM Episode WHERE ID = ?", String.class, videoId.toString());
            if (seriesIdStr != null) {
                return new ListTarget(UUID.fromString(seriesIdStr), "series");
            }
        } catch (Exception ignored) {}

        try {
            List<Map<String, Object>> upcomings = jdbcTemplate.queryForList(
                    "SELECT TOP 1 ID, ReferenceId FROM Upcoming WHERE ID = ?", videoId.toString());
            if (!upcomings.isEmpty()) {
                Object refObj = upcomings.get(0).get("ReferenceId");
                if (refObj != null) {
                    UUID refId = UUID.fromString(refObj.toString());
                    if (!refId.equals(videoId)) {
                        ListTarget resolved = resolveListTarget(refId);
                        if (resolved != null) {
                            return resolved;
                        }
                    }
                }
                return new ListTarget(videoId, "upcoming");
            }
        } catch (Exception ignored) {}

        return null;
    }

    @PostMapping("/delete-list")
    public ResponseEntity<?> deleteList(
            @RequestParam("title") String title,
            @CookieValue(value = "wdiAuth", required = false) String cookie) {
        try {
            UUID userId = resolveUserId(cookie);
            if (userId == null)
                return ResponseEntity.status(401).build();

            jdbcTemplate.update("DELETE FROM UserLists WHERE UserID = ? AND Name = ?", userId.toString(), title);
            return ResponseEntity.ok(Map.of("Result", 1, "Message", "List deleted"));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("Result", 0, "Message", "Error: " + e.getMessage()));
        }
    }

    @PostMapping("/rename-list")
    public ResponseEntity<?> renameList(
            @RequestParam("title") String title,
            @RequestParam("newTitle") String newTitle,
            @CookieValue(value = "wdiAuth", required = false) String cookie) {
        try {
            UUID userId = resolveUserId(cookie);
            if (userId == null)
                return ResponseEntity.status(401).build();

            jdbcTemplate.update("UPDATE UserLists SET Name = ? WHERE UserID = ? AND Name = ?", newTitle,
                    userId.toString(), title);
            return ResponseEntity.ok(Map.of("Result", 1, "Message", "List renamed"));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("Result", 0, "Message", "Error: " + e.getMessage()));
        }
    }
}
