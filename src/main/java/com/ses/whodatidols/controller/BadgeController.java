package com.ses.whodatidols.controller;

import com.ses.whodatidols.model.Person;
import com.ses.whodatidols.repository.BadgeRepository;
import com.ses.whodatidols.repository.PersonRepository;
import com.ses.whodatidols.service.BadgeCatalog;
import com.ses.whodatidols.service.BadgeService;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@Controller
public class BadgeController {

    private final BadgeService badgeService;
    private final BadgeRepository badgeRepository;
    private final PersonRepository personRepository;

    public BadgeController(BadgeService badgeService,
                           BadgeRepository badgeRepository,
                           PersonRepository personRepository) {
        this.badgeService = badgeService;
        this.badgeRepository = badgeRepository;
        this.personRepository = personRepository;
    }

    @GetMapping({"/gizli-kapi", "/secret-door"})
    public ResponseEntity<Resource> getSecretDoorPage(@CookieValue(name = "wdiAuth", required = false) String cookie) {
        UUID userId = personRepository.findUserIdByCookie(cookie);
        if (userId != null) {
            try {
                badgeService.triggerSecretDoor(userId);
            } catch (Exception ignored) {}
        }
        try {
            Resource htmlPage = new ClassPathResource("static/secret-door/html/secret-door.html");
            if (!htmlPage.exists()) {
                return ResponseEntity.notFound().build();
            }
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_TYPE, MediaType.TEXT_HTML_VALUE)
                    .body(htmlPage);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @PostMapping("/api/badges/ping")
    @ResponseBody
    public ResponseEntity<?> activityPing(@CookieValue(name = "wdiAuth", required = false) String cookie) {
        UUID userId = personRepository.findUserIdByCookie(cookie);
        if (userId == null) {
            return ResponseEntity.ok(Map.of("authenticated", false, "newlyUnlocked", Collections.emptyList()));
        }
        List<Map<String, Object>> pending = badgeService.recordActivityPing(userId);
        return ResponseEntity.ok(Map.of("authenticated", true, "newlyUnlocked", pending));
    }

    @GetMapping("/api/badges/pending")
    @ResponseBody
    public ResponseEntity<?> getPending(@CookieValue(name = "wdiAuth", required = false) String cookie) {
        UUID userId = personRepository.findUserIdByCookie(cookie);
        if (userId == null) {
            return ResponseEntity.ok(Map.of("authenticated", false, "pending", Collections.emptyList()));
        }
        badgeService.evaluateUserBadges(userId);
        List<Map<String, Object>> pending = badgeService.getPendingNotifications(userId);
        return ResponseEntity.ok(Map.of("authenticated", true, "pending", pending));
    }

    @PostMapping("/api/badges/acknowledge")
    @ResponseBody
    public ResponseEntity<?> acknowledge(
            @CookieValue(name = "wdiAuth", required = false) String cookie,
            @RequestBody(required = false) Map<String, List<String>> body) {
        UUID userId = personRepository.findUserIdByCookie(cookie);
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        List<String> codes = body != null ? body.get("codes") : Collections.emptyList();
        badgeService.acknowledgeNotifications(userId, codes);
        return ResponseEntity.ok(Map.of("success", true));
    }

    @PostMapping("/api/badges/visit")
    @ResponseBody
    public ResponseEntity<?> trackContentVisit(
            @CookieValue(name = "wdiAuth", required = false) String cookie,
            @RequestBody Map<String, String> body) {
        UUID userId = personRepository.findUserIdByCookie(cookie);
        if (userId == null || body == null || body.get("contentId") == null) {
            return ResponseEntity.ok(Map.of("success", false, "newlyUnlocked", Collections.emptyList()));
        }
        try {
            UUID contentId = UUID.fromString(body.get("contentId").trim());
            String contentType = body.getOrDefault("contentType", "content");
            List<Map<String, Object>> pending = badgeService.recordContentVisitAndEvaluate(userId, contentId, contentType);
            return ResponseEntity.ok(Map.of("success", true, "newlyUnlocked", pending));
        } catch (Exception e) {
            return ResponseEntity.ok(Map.of("success", false, "newlyUnlocked", Collections.emptyList()));
        }
    }

    @PostMapping("/api/badges/showcase")
    @ResponseBody
    public ResponseEntity<?> toggleShowcase(
            @CookieValue(name = "wdiAuth", required = false) String cookie,
            @RequestBody Map<String, String> body) {
        UUID userId = personRepository.findUserIdByCookie(cookie);
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("success", false, "message", "Oturum açmanız gerekiyor."));
        }
        String code = body != null ? body.get("code") : null;
        if (code == null || code.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Rozet kodu zorunludur."));
        }
        try {
            boolean updated = badgeService.toggleShowcase(userId, code.trim());
            if (!updated) {
                return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Bu rozet henüz kazanılmamış."));
            }
            Map<String, Object> badgesPayload = badgeService.getBadgesForProfile(userId);
            return ResponseEntity.ok(Map.of("success", true, "badges", badgesPayload));
        } catch (IllegalStateException ex) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", ex.getMessage()));
        }
    }

    @PostMapping("/api/badges/solve-cipher")
    @ResponseBody
    public ResponseEntity<?> solveCipher(
            @CookieValue(name = "wdiAuth", required = false) String cookie,
            @RequestBody Map<String, String> body) {
        UUID userId = personRepository.findUserIdByCookie(cookie);
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("success", false, "message", "Şifreyi çözmek için oturum açmalısınız."));
        }
        String answer = body != null ? body.get("answer") : "";
        return ResponseEntity.ok(badgeService.solveCipher(userId, answer));
    }

    @PostMapping("/api/badges/claim-treasure")
    @ResponseBody
    public ResponseEntity<?> claimTreasure(
            @CookieValue(name = "wdiAuth", required = false) String cookie,
            @RequestBody(required = false) Map<String, String> body) {
        UUID userId = personRepository.findUserIdByCookie(cookie);
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("success", false, "message", "Oturum açmalısınız."));
        }
        String stepKey = body != null ? body.get("step") : "3";
        return ResponseEntity.ok(badgeService.claimTreasureStep(userId, stepKey));
    }

    @GetMapping("/api/badges/series-rating/{seriesId}")
    @ResponseBody
    public ResponseEntity<?> getSeriesRating(
            @PathVariable("seriesId") UUID seriesId,
            @CookieValue(name = "wdiAuth", required = false) String cookie) {
        UUID userId = personRepository.findUserIdByCookie(cookie);
        return ResponseEntity.ok(badgeRepository.getSeriesRatingSummary(seriesId, userId));
    }

    @PostMapping("/api/badges/series-rating")
    @ResponseBody
    public ResponseEntity<?> rateSeries(
            @CookieValue(name = "wdiAuth", required = false) String cookie,
            @RequestBody Map<String, Object> body) {
        UUID userId = personRepository.findUserIdByCookie(cookie);
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("success", false, "message", "Değerlendirme yapmak için oturum açmalısınız."));
        }
        try {
            UUID seriesId = UUID.fromString(String.valueOf(body.get("seriesId")));
            int rating = Integer.parseInt(String.valueOf(body.get("rating")));
            if (rating < 1 || rating > 5) {
                return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Puan 1 ile 5 arasında olmalıdır."));
            }
            badgeRepository.upsertSeriesRating(userId, seriesId, rating);
            badgeService.evaluateUserBadges(userId);
            Map<String, Object> summary = badgeRepository.getSeriesRatingSummary(seriesId, userId);
            summary.put("success", true);
            summary.put("newlyUnlocked", badgeService.getPendingNotifications(userId));
            return ResponseEntity.ok(summary);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Geçersiz puanlama isteği."));
        }
    }

    @PostMapping("/api/badges/follow/{nickname:.+}")
    @ResponseBody
    public ResponseEntity<?> toggleFollow(
            @PathVariable("nickname") String nickname,
            @CookieValue(name = "wdiAuth", required = false) String cookie) {
        UUID followerId = personRepository.findUserIdByCookie(cookie);
        if (followerId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("success", false, "message", "Oturum açmalısınız."));
        }
        Optional<Person> followerOpt = personRepository.findById(followerId);
        Optional<Person> targetOpt = personRepository.findByNickname(nickname);
        if (followerOpt.isEmpty() || targetOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("success", false, "message", "Kullanıcı bulunamadı."));
        }
        Person follower = followerOpt.get();
        Person target = targetOpt.get();
        if (follower.getId().equals(target.getId())) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Kendinizi takip edemezsiniz."));
        }

        boolean isFounder = "KURUCU".equalsIgnoreCase(follower.getRole());
        boolean following = badgeRepository.toggleFollowUser(follower.getId(), target.getId(), isFounder);
        if (following && isFounder) {
            badgeService.evaluateUserBadges(target.getId());
        }
        int followersCount = badgeRepository.getFollowerCount(target.getId());
        return ResponseEntity.ok(Map.of(
                "success", true,
                "following", following,
                "followersCount", followersCount,
                "foundersFavoriteGranted", following && isFounder
        ));
    }

    @GetMapping("/api/watch-status")
    @ResponseBody
    public ResponseEntity<?> getWatchStatus(
            @RequestParam("contentId") String contentIdRaw,
            @CookieValue(name = "wdiAuth", required = false) String cookie) {
        UUID userId = personRepository.findUserIdByCookie(cookie);
        if (userId == null) {
            return ResponseEntity.ok(Map.of("authenticated", false, "status", ""));
        }
        try {
            UUID contentId = UUID.fromString(contentIdRaw.trim());
            Map<String, Object> result = badgeRepository.getWatchStatusForContent(userId, contentId);
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("authenticated", true);
            body.put("status", result.get("status") != null ? result.get("status") : "");
            body.put("resolvedContentId", result.get("resolvedContentId"));
            body.put("resolvedContentType", result.get("resolvedContentType"));
            return ResponseEntity.ok(body);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Geçersiz içerik kimliği."));
        }
    }

    @GetMapping("/api/watch-status/series/{seriesId}")
    @ResponseBody
    public ResponseEntity<?> getSeriesEpisodeWatchStatuses(
            @PathVariable("seriesId") String seriesIdRaw,
            @CookieValue(name = "wdiAuth", required = false) String cookie) {
        UUID userId = personRepository.findUserIdByCookie(cookie);
        if (userId == null) {
            return ResponseEntity.ok(Map.of("authenticated", false, "statuses", Collections.emptyMap()));
        }
        try {
            UUID seriesId = UUID.fromString(seriesIdRaw.trim());
            Map<String, String> statuses = badgeRepository.getEpisodeWatchStatusesBySeries(userId, seriesId);
            return ResponseEntity.ok(Map.of("authenticated", true, "statuses", statuses));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Geçersiz dizi kimliği."));
        }
    }

    @PostMapping("/api/watch-status")
    @ResponseBody
    public ResponseEntity<?> updateWatchStatus(
            @RequestBody Map<String, Object> body,
            @CookieValue(name = "wdiAuth", required = false) String cookie) {
        UUID userId = personRepository.findUserIdByCookie(cookie);
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("success", false, "message", "Durum belirlemek için oturum açmalısınız."));
        }
        try {
            String contentIdRaw = body != null && body.get("contentId") != null ? String.valueOf(body.get("contentId")).trim() : "";
            String statusRaw = body != null && body.get("status") != null ? String.valueOf(body.get("status")).trim() : "";
            UUID contentId = UUID.fromString(contentIdRaw);

            Map<String, Object> saved;
            if (statusRaw.isEmpty() || "NONE".equalsIgnoreCase(statusRaw) || "CLEAR".equalsIgnoreCase(statusRaw)) {
                saved = badgeRepository.deleteWatchStatus(userId, contentId);
            } else {
                saved = badgeRepository.upsertWatchStatus(userId, contentId, statusRaw);
            }

            badgeService.evaluateUserBadges(userId);
            Map<String, Object> response = new LinkedHashMap<>();
            response.put("success", true);
            response.put("status", saved.get("status") != null ? saved.get("status") : "");
            response.put("resolvedContentId", saved.get("resolvedContentId"));
            response.put("resolvedContentType", saved.get("resolvedContentType"));
            response.put("newlyUnlocked", badgeService.getPendingNotifications(userId));
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", e.getMessage() != null ? e.getMessage() : "Geçersiz istek."));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Durum güncellenemedi."));
        }
    }

    @GetMapping("/admin/badges/catalog")
    @ResponseBody
    public ResponseEntity<?> adminGetBadgeCatalog() {
        return ResponseEntity.ok(badgeService.getAdminCatalogStats());
    }

    @GetMapping("/admin/badges/users/search")
    @ResponseBody
    public ResponseEntity<?> adminSearchBadgeUsers(@RequestParam(name = "q", required = false) String query) {
        return ResponseEntity.ok(Map.of(
                "success", true,
                "users", badgeRepository.searchUsersForBadgeAdmin(query)
        ));
    }

    @GetMapping("/admin/badges/user/{userId}")
    @ResponseBody
    public ResponseEntity<?> adminGetUserBadges(
            @PathVariable("userId") UUID userId,
            @RequestParam(name = "platform", defaultValue = "whodatidols") String platform) {
        try {
            Map<String, Object> payload = "bldizi".equalsIgnoreCase(platform)
                    ? badgeService.getAdminUserBadges(userId, "bldizi")
                    : badgeService.getAdminUserBadges(userId);
            return ResponseEntity.ok(payload);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    @PostMapping("/admin/badges/grant")
    @ResponseBody
    public ResponseEntity<?> adminGrantBadge(@RequestBody Map<String, String> body) {
        String badgeCode = body != null ? body.get("badgeCode") : null;
        String platform = body != null ? body.get("platform") : "whodatidols";
        boolean isBl = "bldizi".equalsIgnoreCase(platform) || "bl".equalsIgnoreCase(platform);
        Optional<Person> targetOpt = resolveAdminTargetUser(body);
        if (targetOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("success", false, "message", "Kullanıcı bulunamadı."));
        }
        try {
            UUID userId = targetOpt.get().getId();
            Integer requestedTier = null;
            if (body != null && body.get("tier") != null && !body.get("tier").isBlank()) {
                try {
                    requestedTier = Integer.parseInt(body.get("tier").trim());
                } catch (NumberFormatException ignored) {}
            }
            boolean newlyGranted = requestedTier != null
                    ? badgeService.adminGrantBadge(userId, badgeCode, requestedTier, isBl ? "bldizi" : "whodatidols")
                    : (isBl
                        ? badgeService.adminGrantBadge(userId, badgeCode, "bldizi")
                        : badgeService.adminGrantBadge(userId, badgeCode));
            Map<String, Object> updated = isBl
                    ? badgeService.getAdminUserBadges(userId, "bldizi")
                    : badgeService.getAdminUserBadges(userId);
            updated.put("newlyGranted", newlyGranted);
            updated.put("message", newlyGranted
                    ? "Rozet kullanıcıya verildi (müzikli bildirim kuyruğa eklendi)."
                    : "Bu rozet kullanıcıda zaten mevcut (yeniden doğrulandı).");
            return ResponseEntity.ok(updated);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    @PostMapping("/admin/badges/revoke")
    @ResponseBody
    public ResponseEntity<?> adminRevokeBadge(@RequestBody Map<String, String> body) {
        String badgeCode = body != null ? body.get("badgeCode") : null;
        String platform = body != null ? body.get("platform") : "whodatidols";
        boolean isBl = "bldizi".equalsIgnoreCase(platform) || "bl".equalsIgnoreCase(platform);
        Optional<Person> targetOpt = resolveAdminTargetUser(body);
        if (targetOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("success", false, "message", "Kullanıcı bulunamadı."));
        }
        try {
            UUID userId = targetOpt.get().getId();
            boolean removed = isBl
                    ? badgeService.adminRevokeBadge(userId, badgeCode, "bldizi")
                    : badgeService.adminRevokeBadge(userId, badgeCode);
            Map<String, Object> updated = isBl
                    ? badgeService.getAdminUserBadges(userId, "bldizi")
                    : badgeService.getAdminUserBadges(userId);
            updated.put("removed", removed);
            updated.put("message", removed
                    ? "Rozet kullanıcıdan geri alındı."
                    : "Kullanıcıda kaldırılacak rozet kaydı yoktu, otomatik kazanım engellendi.");
            return ResponseEntity.ok(updated);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    @PostMapping("/admin/badges/recalculate/{userId}")
    @ResponseBody
    public ResponseEntity<?> adminRecalculateUserBadges(
            @PathVariable("userId") UUID userId,
            @RequestParam(name = "platform", defaultValue = "whodatidols") String platform) {
        try {
            boolean isBl = "bldizi".equalsIgnoreCase(platform) || "bl".equalsIgnoreCase(platform);
            List<String> unlockedNow = isBl
                    ? badgeService.evaluateUserBadges(userId, "bldizi")
                    : badgeService.evaluateUserBadges(userId);
            Map<String, Object> updated = isBl
                    ? badgeService.getAdminUserBadges(userId, "bldizi")
                    : badgeService.getAdminUserBadges(userId);
            updated.put("recalculatedCount", unlockedNow.size());
            updated.put("message", unlockedNow.isEmpty()
                    ? "Tüm başarım kuralları yeniden kontrol edildi."
                    : unlockedNow.size() + " yeni rozet kazandırıldı.");
            return ResponseEntity.ok(updated);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    @PostMapping("/admin/badges/bulk-grant")
    @ResponseBody
    public ResponseEntity<?> adminBulkGrantBadge(@RequestBody Map<String, String> body) {
        String badgeCode = body != null ? body.get("badgeCode") : null;
        String nicknamesRaw = body != null ? body.get("nicknames") : "";
        String platform = body != null ? body.get("platform") : "whodatidols";
        boolean isBl = "bldizi".equalsIgnoreCase(platform) || "bl".equalsIgnoreCase(platform);
        if (badgeCode == null || !BadgeCatalog.BY_CODE.containsKey(badgeCode)) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Geçersiz rozet seçimi."));
        }
        if (nicknamesRaw == null || nicknamesRaw.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "En az bir kullanıcı adı girmelisiniz."));
        }
        String[] parts = nicknamesRaw.split("[,;\\n\\r]+");
        List<String> grantedUsers = new ArrayList<>();
        List<String> notFoundUsers = new ArrayList<>();
        List<String> alreadyHadUsers = new ArrayList<>();

        for (String raw : parts) {
            String nick = raw.trim();
            if (nick.isEmpty()) continue;
            Optional<Person> opt = personRepository.findByNickname(nick);
            if (opt.isEmpty()) {
                notFoundUsers.add(nick);
                continue;
            }
            boolean added = isBl
                    ? badgeService.adminGrantBadge(opt.get().getId(), badgeCode, "bldizi")
                    : badgeService.adminGrantBadge(opt.get().getId(), badgeCode);
            if (added) {
                grantedUsers.add(opt.get().getNickname());
            } else {
                alreadyHadUsers.add(opt.get().getNickname());
            }
        }

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("success", true);
        res.put("grantedUsers", grantedUsers);
        res.put("alreadyHadUsers", alreadyHadUsers);
        res.put("notFoundUsers", notFoundUsers);
        res.put("message", grantedUsers.size() + " kullanıcıya rozet verildi"
                + (alreadyHadUsers.isEmpty() ? "" : ", " + alreadyHadUsers.size() + " kullanıcıda zaten mevcut")
                + (notFoundUsers.isEmpty() ? "." : ", " + notFoundUsers.size() + " kullanıcı bulunamadı."));
        return ResponseEntity.ok(res);
    }

    private Optional<Person> resolveAdminTargetUser(Map<String, String> body) {
        if (body == null) return Optional.empty();
        String userIdRaw = body.get("userId");
        if (userIdRaw != null && !userIdRaw.isBlank()) {
            try {
                return personRepository.findById(UUID.fromString(userIdRaw.trim()));
            } catch (IllegalArgumentException ignored) {}
        }
        String nickname = body.get("nickname");
        if (nickname != null && !nickname.isBlank()) {
            return personRepository.findByNickname(nickname.trim());
        }
        return Optional.empty();
    }

    @PostMapping("/admin/badges/grant-event")
    @ResponseBody
    public ResponseEntity<?> adminGrantEventBadge(@RequestBody Map<String, String> body) {
        String nickname = body != null ? body.get("nickname") : null;
        String eventKey = body != null ? body.get("eventKey") : "LUCKY_STAR";
        String platform = body != null ? body.get("platform") : "whodatidols";
        boolean isBl = "bldizi".equalsIgnoreCase(platform) || "bl".equalsIgnoreCase(platform);
        if (nickname == null || nickname.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Kullanıcı adı gerekli."));
        }
        Optional<Person> targetOpt = personRepository.findByNickname(nickname.trim());
        if (targetOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("success", false, "message", "Kullanıcı bulunamadı."));
        }
        UUID targetId = targetOpt.get().getId();
        if (isBl) {
            badgeRepository.recordUniqueEvent(targetId, eventKey, "admin_granted", "bldizi");
            badgeService.evaluateUserBadges(targetId, "bldizi");
        } else {
            badgeRepository.recordUniqueEvent(targetId, eventKey, "admin_granted");
            badgeService.evaluateUserBadges(targetId);
        }
        return ResponseEntity.ok(Map.of("success", true, "message", nickname + " kullanıcısına etkinlik rozeti işlendi."));
    }
}
