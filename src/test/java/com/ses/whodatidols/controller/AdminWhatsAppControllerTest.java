package com.ses.whodatidols.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class AdminWhatsAppControllerTest {

    private HttpServer mockServer;
    private String baseUrl;
    private final AtomicReference<String> receivedApiKey = new AtomicReference<>();
    private final AtomicReference<String> receivedPath = new AtomicReference<>();

    @BeforeEach
    void setUp() throws IOException {
        mockServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        mockServer.createContext("/", exchange -> {
            receivedApiKey.set(exchange.getRequestHeaders().getFirst("X-API-Key"));
            receivedPath.set(exchange.getRequestURI().toString());
            byte[] body = "{\"connected\":true,\"whatsapp_state\":\"WORKING\"}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(body);
            }
        });
        mockServer.start();
        baseUrl = "http://127.0.0.1:" + mockServer.getAddress().getPort();
    }

    @AfterEach
    void tearDown() {
        if (mockServer != null) {
            mockServer.stop(0);
        }
    }

    @Test
    void forwardsStatusWithServerSideApiKey() {
        AdminWhatsAppController controller = new AdminWhatsAppController(baseUrl, "secret-admin-key", new ObjectMapper());
        ResponseEntity<String> res = controller.getStatus();

        assertEquals(HttpStatus.OK, res.getStatusCode());
        assertEquals("secret-admin-key", receivedApiKey.get());
        assertEquals("/api/v1/status", receivedPath.get());
        assertTrue(res.getBody().contains("WORKING"));
    }

    @Test
    void rejectsInvalidSessionAction() {
        AdminWhatsAppController controller = new AdminWhatsAppController(baseUrl, "secret-admin-key", new ObjectMapper());
        ResponseEntity<String> res = controller.controlSession("destroy-all");

        assertEquals(HttpStatus.BAD_REQUEST, res.getStatusCode());
        assertNull(receivedPath.get());
    }

    @Test
    void returnsServiceUnavailableWhenApiKeyMissing() {
        AdminWhatsAppController controller = new AdminWhatsAppController(baseUrl, "", new ObjectMapper());
        ResponseEntity<String> res = controller.getStatus();

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, res.getStatusCode());
        assertTrue(res.getBody().contains("WHATSAPP_ADMIN_API_KEY"));
    }

    @Test
    void returnsServiceUnavailableWhenUpstreamOffline() {
        AdminWhatsAppController controller = new AdminWhatsAppController("http://127.0.0.1:1", "secret-admin-key", new ObjectMapper());
        ResponseEntity<String> res = controller.updateSettings(Map.of("rate_limit_per_minute", 10));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, res.getStatusCode());
    }
}
