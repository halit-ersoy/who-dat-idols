package com.ses.whodatidols.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Server-side admin proxy to the standalone WhatsApp Notification Service.
 * Never exposes API keys to browser JavaScript and never logs QR/message bodies.
 */
@RestController
@RequestMapping("/admin/whatsapp")
public class AdminWhatsAppController {

    private static final Logger log = LoggerFactory.getLogger(AdminWhatsAppController.class);
    private static final Set<String> ALLOWED_SESSION_ACTIONS = Set.of("start", "stop", "restart", "logout");

    private final String serviceBaseUrl;
    private final String adminApiKey;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    public AdminWhatsAppController(
            @Value("${whatsapp.service.url:${WHATSAPP_SERVICE_URL:http://127.0.0.1:8050}}") String serviceBaseUrl,
            @Value("${whatsapp.service.admin-api-key:${WHATSAPP_ADMIN_API_KEY:}}") String adminApiKey,
            ObjectMapper objectMapper
    ) {
        this.serviceBaseUrl = serviceBaseUrl == null ? "http://127.0.0.1:8050" : serviceBaseUrl.replaceAll("/+$", "");
        this.adminApiKey = adminApiKey == null ? "" : adminApiKey.trim();
        this.httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(3))
                .build();
        this.objectMapper = objectMapper;
    }

    @GetMapping("/status")
    public ResponseEntity<String> getStatus() {
        return forward("GET", "/api/v1/status", null);
    }

    @GetMapping("/qr")
    public ResponseEntity<String> getQr() {
        return forward("GET", "/api/v1/admin/qr", null);
    }

    @PostMapping("/session/{action}")
    public ResponseEntity<String> controlSession(@PathVariable String action) {
        String normalized = action == null ? "" : action.trim().toLowerCase();
        if (!ALLOWED_SESSION_ACTIONS.contains(normalized)) {
            return jsonError(HttpStatus.BAD_REQUEST, "Geçersiz oturum işlemi.");
        }
        return forward("POST", "/api/v1/admin/session/" + normalized, "{}");
    }

    @GetMapping("/settings")
    public ResponseEntity<String> getSettings() {
        return forward("GET", "/api/v1/admin/settings", null);
    }

    @PutMapping("/settings")
    public ResponseEntity<String> updateSettings(@RequestBody Map<String, Object> body) {
        return forwardJson("PUT", "/api/v1/admin/settings", body);
    }

    @GetMapping("/recipients")
    public ResponseEntity<String> listRecipients() {
        return forward("GET", "/api/v1/admin/recipients", null);
    }

    @PostMapping("/recipients")
    public ResponseEntity<String> upsertRecipient(@RequestBody Map<String, Object> body) {
        return forwardJson("POST", "/api/v1/admin/recipients", body);
    }

    @DeleteMapping("/recipients/{alias}")
    public ResponseEntity<String> deleteRecipient(@PathVariable String alias) {
        return forward("DELETE", "/api/v1/admin/recipients/" + encodeSegment(alias), null);
    }

    @GetMapping("/group-aliases")
    public ResponseEntity<String> listGroupAliases() {
        return forward("GET", "/api/v1/admin/group-aliases", null);
    }

    @PostMapping("/group-aliases")
    public ResponseEntity<String> upsertGroupAlias(@RequestBody Map<String, Object> body) {
        return forwardJson("POST", "/api/v1/admin/group-aliases", body);
    }

    @DeleteMapping("/group-aliases/{alias}")
    public ResponseEntity<String> deleteGroupAlias(@PathVariable String alias) {
        return forward("DELETE", "/api/v1/admin/group-aliases/" + encodeSegment(alias), null);
    }

    @GetMapping("/groups")
    public ResponseEntity<String> listGroups(@RequestParam(defaultValue = "true") boolean includeWaha) {
        return forward("GET", "/api/v1/groups?include_waha=" + includeWaha, null);
    }

    @GetMapping("/queue")
    public ResponseEntity<String> getQueue(@RequestParam(defaultValue = "100") int limit) {
        int safe = Math.max(1, Math.min(limit, 500));
        return forward("GET", "/api/v1/queue?limit=" + safe, null);
    }

    @GetMapping("/history")
    public ResponseEntity<String> getHistory(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String level,
            @RequestParam(required = false) String source
    ) {
        StringBuilder qs = new StringBuilder();
        qs.append("page=").append(Math.max(1, page));
        qs.append("&page_size=").append(Math.max(1, Math.min(pageSize, 100)));
        if (status != null && !status.isBlank()) {
            qs.append("&status=").append(encodeSegment(status.trim()));
        }
        if (level != null && !level.isBlank()) {
            qs.append("&level=").append(encodeSegment(level.trim()));
        }
        if (source != null && !source.isBlank()) {
            qs.append("&source=").append(encodeSegment(source.trim()));
        }
        return forward("GET", "/api/v1/history?" + qs, null);
    }

    @PostMapping("/retry/{messageId}")
    public ResponseEntity<String> retryMessage(@PathVariable String messageId) {
        return forward("POST", "/api/v1/retry/" + encodeSegment(messageId), "{}");
    }

    @PostMapping("/messages/{messageId}/cancel")
    public ResponseEntity<String> cancelMessage(@PathVariable String messageId) {
        return forward("POST", "/api/v1/admin/messages/" + encodeSegment(messageId) + "/cancel", "{}");
    }

    @GetMapping("/audit-logs")
    public ResponseEntity<String> getAuditLogs(@RequestParam(defaultValue = "50") int limit) {
        int safe = Math.max(1, Math.min(limit, 200));
        return forward("GET", "/api/v1/admin/audit-logs?limit=" + safe, null);
    }

    @PostMapping("/test/send")
    public ResponseEntity<String> testSend(@RequestBody Map<String, Object> body) {
        Map<String, Object> payload = new LinkedHashMap<>(body);
        payload.putIfAbsent("source", "WDI-PANEL");
        return forwardJson("POST", "/api/v1/send", payload);
    }

    @PostMapping("/test/notify")
    public ResponseEntity<String> testNotify(@RequestBody Map<String, Object> body) {
        Map<String, Object> payload = new LinkedHashMap<>(body);
        payload.putIfAbsent("source", "WDI-PANEL");
        return forwardJson("POST", "/api/v1/notify", payload);
    }

    @PostMapping("/test/send-group")
    public ResponseEntity<String> testSendGroup(@RequestBody Map<String, Object> body) {
        Map<String, Object> payload = new LinkedHashMap<>(body);
        payload.putIfAbsent("source", "WDI-PANEL");
        return forwardJson("POST", "/api/v1/send-group", payload);
    }

    private ResponseEntity<String> forwardJson(String method, String path, Object body) {
        try {
            String json = objectMapper.writeValueAsString(body == null ? Map.of() : body);
            return forward(method, path, json);
        } catch (Exception e) {
            return jsonError(HttpStatus.BAD_REQUEST, "Geçersiz JSON verisi.");
        }
    }

    private ResponseEntity<String> forward(String method, String path, String jsonBody) {
        if (adminApiKey.isEmpty()) {
            return jsonError(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "WHATSAPP_ADMIN_API_KEY sunucu ortam değişkeni tanımlanmamış."
            );
        }
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder()
                    .uri(URI.create(serviceBaseUrl + path))
                    .timeout(Duration.ofSeconds(10))
                    .header("X-API-Key", adminApiKey)
                    .header("Accept", "application/json");

            if ("POST".equals(method) || "PUT".equals(method)) {
                builder.header("Content-Type", "application/json");
                builder.method(method, HttpRequest.BodyPublishers.ofString(jsonBody == null ? "{}" : jsonBody, StandardCharsets.UTF_8));
            } else {
                builder.method(method, HttpRequest.BodyPublishers.noBody());
            }

            HttpResponse<String> response = httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            return ResponseEntity.status(response.statusCode())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(response.body() == null || response.body().isBlank() ? "{}" : response.body());
        } catch (Exception ex) {
            log.warn("WhatsApp service unreachable ({} {}): {}", method, path, ex.getClass().getSimpleName());
            return jsonError(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "WhatsApp bildirim servisine ulaşılamıyor. Servisin çalıştığından emin olun."
            );
        }
    }

    private String encodeSegment(String raw) {
        return URLEncoder.encode(raw == null ? "" : raw, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private ResponseEntity<String> jsonError(HttpStatus status, String message) {
        try {
            String body = objectMapper.writeValueAsString(Map.of("ok", false, "detail", message));
            return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON).body(body);
        } catch (Exception ignored) {
            return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON)
                    .body("{\"ok\":false,\"detail\":\"Sunucu hatasi\"}");
        }
    }
}
