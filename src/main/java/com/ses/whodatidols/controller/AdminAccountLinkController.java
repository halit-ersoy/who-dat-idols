package com.ses.whodatidols.controller;

import com.ses.whodatidols.repository.AccountLinkRepository;
import com.ses.whodatidols.service.AccountLinkService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/admin/account-links")
public class AdminAccountLinkController {

    private final AccountLinkService accountLinkService;
    private final AccountLinkRepository accountLinkRepository;

    @Autowired
    public AdminAccountLinkController(AccountLinkService accountLinkService,
                                      AccountLinkRepository accountLinkRepository) {
        this.accountLinkService = accountLinkService;
        this.accountLinkRepository = accountLinkRepository;
    }

    @GetMapping("/clusters")
    public ResponseEntity<Map<String, Object>> getClusters(
            @RequestParam(value = "minLevel", defaultValue = "ALL") String minLevel,
            @RequestParam(value = "includeDismissed", defaultValue = "false") boolean includeDismissed,
            @RequestParam(value = "onlyWithBanned", defaultValue = "false") boolean onlyWithBanned,
            @RequestParam(value = "search", defaultValue = "") String search) {
        return ResponseEntity.ok(accountLinkService.getPairsReport(minLevel, includeDismissed, onlyWithBanned, search));
    }

    @GetMapping("/summary-counts")
    public ResponseEntity<Map<String, Map<String, Object>>> getSummaryCounts() {
        return ResponseEntity.ok(accountLinkService.getUserSummaryCounts());
    }

    @GetMapping("/user/{userId}")
    public ResponseEntity<Map<String, Object>> getUserDetail(@PathVariable("userId") UUID userId) {
        return ResponseEntity.ok(accountLinkService.getUserDetail(userId));
    }

    @PostMapping("/decision")
    public ResponseEntity<Map<String, Object>> saveDecision(
            @RequestBody Map<String, String> body,
            Authentication authentication) {
        if (body == null) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Geçersiz istek."));
        }
        String userAStr = body.get("userA");
        String userBStr = body.get("userB");
        String status = body.getOrDefault("status", "").trim().toUpperCase();
        String note = body.get("note");

        if (userAStr == null || userBStr == null) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "İki kullanıcı kimliği gereklidir."));
        }
        UUID userA;
        UUID userB;
        try {
            userA = UUID.fromString(userAStr.trim());
            userB = UUID.fromString(userBStr.trim());
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Geçersiz kullanıcı UUID."));
        }
        if (userA.equals(userB)) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Aynı kullanıcı seçilemez."));
        }

        if ("RESET".equals(status) || "OPEN".equals(status)) {
            accountLinkRepository.deleteDecision(userA, userB);
            return ResponseEntity.ok(Map.of("success", true, "status", "OPEN"));
        }
        if (!"CONFIRMED".equals(status) && !"DISMISSED".equals(status)) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Durum CONFIRMED, DISMISSED veya RESET olmalıdır."));
        }

        String decidedBy = (authentication != null && authentication.getName() != null)
                ? authentication.getName() : "admin";
        accountLinkRepository.saveDecision(userA, userB, status, note, decidedBy);
        return ResponseEntity.ok(Map.of("success", true, "status", status));
    }

    @PostMapping("/ban-linked")
    public ResponseEntity<Map<String, Object>> banLinked(@RequestBody Map<String, Object> body) {
        if (body == null) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Geçersiz istek."));
        }
        String reason = body.get("reason") != null ? body.get("reason").toString().trim() : "";
        if (reason.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Yasaklama nedeni zorunludur."));
        }

        UUID primaryUserId = null;
        if (body.get("primaryUserId") != null && !body.get("primaryUserId").toString().isBlank()) {
            try {
                primaryUserId = UUID.fromString(body.get("primaryUserId").toString().trim());
            } catch (IllegalArgumentException ignored) {
            }
        }

        List<UUID> userIds = new ArrayList<>();
        Object rawIds = body.get("userIds");
        if (rawIds instanceof Collection<?> col) {
            for (Object item : col) {
                if (item == null) continue;
                try {
                    userIds.add(UUID.fromString(item.toString().trim()));
                } catch (IllegalArgumentException ignored) {
                }
            }
        }

        if (primaryUserId == null && userIds.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "En az bir hesap seçilmelidir."));
        }

        boolean banSharedIps = Boolean.TRUE.equals(body.get("banSharedIps"))
                || "true".equalsIgnoreCase(String.valueOf(body.get("banSharedIps")));

        List<String> sharedIps = new ArrayList<>();
        Object rawIps = body.get("sharedIps");
        if (rawIps instanceof Collection<?> col) {
            for (Object ip : col) {
                if (ip != null && !ip.toString().isBlank()) {
                    sharedIps.add(ip.toString().trim());
                }
            }
        }

        return ResponseEntity.ok(accountLinkService.banLinkedAccounts(
                userIds, primaryUserId, reason, banSharedIps, sharedIps));
    }
}
