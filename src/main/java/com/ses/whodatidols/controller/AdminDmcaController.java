package com.ses.whodatidols.controller;

import com.ses.whodatidols.model.DmcaNotice;
import com.ses.whodatidols.service.DmcaService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/admin/api/dmca")
public class AdminDmcaController {

    private final DmcaService dmcaService;

    public AdminDmcaController(DmcaService dmcaService) {
        this.dmcaService = dmcaService;
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> list(
            @RequestParam(value = "site", defaultValue = "ALL") String site,
            @RequestParam(value = "status", defaultValue = "ALL") String status,
            @RequestParam(value = "search", required = false) String search) {
        Map<String, Object> response = new HashMap<>();
        response.put("success", true);
        response.put("notices", dmcaService.listNotices(site, status, search));
        response.put("stats", dmcaService.getStats(site));
        response.put("settings", dmcaService.getSettingsMap());
        return ResponseEntity.ok(response);
    }

    @GetMapping("/health-check")
    public ResponseEntity<Map<String, Object>> healthCheck() {
        try {
            return ResponseEntity.ok(dmcaService.runHealthCheck());
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of(
                    "success", false,
                    "overallStatus", "ERROR",
                    "message", "Sağlık kontrolü sırasında hata: " + e.getMessage()
            ));
        }
    }

    @PostMapping("/sync")
    public ResponseEntity<Map<String, Object>> syncMailboxes() {
        try {
            return ResponseEntity.ok(dmcaService.syncMailboxes());
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of(
                    "success", false,
                    "message", "Posta taraması başarısız: " + e.getMessage()
            ));
        }
    }

    @PostMapping("/parse")
    public ResponseEntity<Map<String, Object>> parseRaw(@RequestBody Map<String, String> body) {
        try {
            String rawText = body != null ? body.get("rawText") : null;
            String defaultSite = body != null ? body.getOrDefault("defaultSite", "whodatidols") : "whodatidols";
            if (rawText == null || rawText.isBlank()) {
                return ResponseEntity.badRequest().body(Map.of(
                        "success", false,
                        "message", "Lütfen e-posta içeriğini yapıştırınız."
                ));
            }
            return ResponseEntity.ok(dmcaService.importRawText(rawText, defaultSite));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of(
                    "success", false,
                    "message", "Ayrıştırma hatası: " + e.getMessage()
            ));
        }
    }

    @PostMapping("/{id}/draft")
    public ResponseEntity<Map<String, Object>> updateDraft(
            @PathVariable("id") UUID id,
            @RequestBody Map<String, String> body) {
        try {
            String defenseText = body != null ? body.get("defenseText") : null;
            String emailSubject = body != null ? body.get("emailSubject") : null;
            String emailBody = body != null ? body.get("emailBody") : null;
            DmcaNotice updated = dmcaService.updateDraft(id, defenseText, emailSubject, emailBody);
            return ResponseEntity.ok(Map.of("success", true, "notice", updated));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    @PostMapping("/{id}/refresh-draft")
    public ResponseEntity<Map<String, Object>> refreshDraft(@PathVariable("id") UUID id) {
        try {
            DmcaNotice updated = dmcaService.refreshDraft(id);
            return ResponseEntity.ok(Map.of("success", true, "notice", updated));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    @PostMapping("/{id}/status")
    public ResponseEntity<Map<String, Object>> updateStatus(
            @PathVariable("id") UUID id,
            @RequestBody Map<String, String> body) {
        try {
            String status = body != null ? body.get("status") : null;
            String notes = body != null ? body.get("notes") : null;
            dmcaService.updateStatus(id, status, notes);
            return ResponseEntity.ok(Map.of("success", true));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    @PostMapping("/{id}/prepare-appeal")
    public ResponseEntity<Map<String, Object>> prepareAppeal(@PathVariable("id") UUID id) {
        try {
            return ResponseEntity.ok(dmcaService.prepareAppeal(id));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    @PostMapping("/{id}/mark-web-appealed")
    public ResponseEntity<Map<String, Object>> markWebAppealed(
            @PathVariable("id") UUID id,
            @RequestBody(required = false) Map<String, String> body) {
        try {
            String notes = body != null ? body.get("notes") : null;
            String editedDefenseText = body != null ? body.get("defenseText") : null;
            DmcaNotice updated = dmcaService.markWebFormAppealed(id, notes, editedDefenseText);
            return ResponseEntity.ok(Map.of("success", true, "notice", updated));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    @PostMapping("/{id}/send-email-appeal")
    public ResponseEntity<Map<String, Object>> sendEmailAppeal(
            @PathVariable("id") UUID id,
            @RequestBody(required = false) Map<String, Object> body) {
        try {
            boolean allowSensitive = body != null && Boolean.parseBoolean(String.valueOf(body.getOrDefault("allowSensitive", "false")));
            String customSubject = body != null && body.get("customSubject") != null ? String.valueOf(body.get("customSubject")) : null;
            String customBody = body != null && body.get("customBody") != null ? String.valueOf(body.get("customBody")) : null;
            DmcaNotice updated = dmcaService.sendEmailCounterNotice(id, allowSensitive, customSubject, customBody);
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "notice", updated,
                    "message", "Onayınız ile 17 U.S.C. § 512(g) karşı bildirimi dmca-agent@google.com adresine gönderildi."
            ));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    @PostMapping("/bulk-abuse-report")
    public ResponseEntity<Map<String, Object>> bulkAbuseReport(@RequestBody(required = false) Map<String, Object> body) {
        try {
            List<UUID> ids = new ArrayList<>();
            if (body != null && body.get("ids") instanceof Collection<?> rawIds) {
                for (Object item : rawIds) {
                    if (item != null && !String.valueOf(item).isBlank()) {
                        ids.add(UUID.fromString(String.valueOf(item).trim()));
                    }
                }
            }
            boolean markReported = body != null && Boolean.parseBoolean(String.valueOf(body.getOrDefault("markReported", "false")));
            return ResponseEntity.ok(dmcaService.generateBulkAbuseReport(ids, markReported));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    @GetMapping("/settings")
    public ResponseEntity<Map<String, Object>> getSettings() {
        Map<String, Object> res = new HashMap<>(dmcaService.getSettingsMap());
        res.put("success", true);
        return ResponseEntity.ok(res);
    }

    @PostMapping("/settings")
    public ResponseEntity<Map<String, Object>> saveSettings(@RequestBody Map<String, Object> body) {
        Map<String, Object> res = new HashMap<>(dmcaService.saveSettings(body));
        res.put("success", true);
        return ResponseEntity.ok(res);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, Object>> delete(@PathVariable("id") UUID id) {
        dmcaService.deleteNotice(id);
        return ResponseEntity.ok(Map.of("success", true));
    }
}
