package com.ses.whodatidols.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ses.whodatidols.config.WebPushConfig;
import com.ses.whodatidols.exception.PushSubscriptionExpiredException;
import com.ses.whodatidols.exception.PushTemporaryException;
import com.ses.whodatidols.model.Person;
import com.ses.whodatidols.model.PushOutboxTask;
import com.ses.whodatidols.model.PushPreferences;
import com.ses.whodatidols.model.PushSubscription;
import com.ses.whodatidols.repository.MessageRepository;
import com.ses.whodatidols.repository.PersonRepository;
import com.ses.whodatidols.repository.PushSubscriptionRepository;
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpServer;
import nl.martijndwars.webpush.Utils;
import org.bouncycastle.jce.interfaces.ECPrivateKey;
import org.bouncycastle.jce.interfaces.ECPublicKey;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.SecureRandom;
import java.security.Security;
import java.security.spec.ECGenParameterSpec;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class WebPushEndToEndCryptoTest {

    private HttpServer server;
    private int serverStatus = 201;
    private final AtomicReference<String> capturedMethod = new AtomicReference<>();
    private final AtomicReference<Headers> capturedHeaders = new AtomicReference<>();
    private final AtomicReference<byte[]> capturedBody = new AtomicReference<>();

    private String vapidPublicKey;
    private String vapidPrivateKey;
    private String clientP256dh;
    private String clientAuth;

    @BeforeAll
    static void registerBouncyCastle() {
        if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null) {
            Security.addProvider(new BouncyCastleProvider());
        }
    }

    @BeforeEach
    void setUp() throws Exception {
        KeyPairGenerator keyGen = KeyPairGenerator.getInstance("EC", "BC");
        keyGen.initialize(new ECGenParameterSpec("secp256r1"));

        KeyPair vapidPair = keyGen.generateKeyPair();
        vapidPublicKey = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(Utils.encode((ECPublicKey) vapidPair.getPublic()));
        vapidPrivateKey = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(Utils.encode((ECPrivateKey) vapidPair.getPrivate()));

        KeyPair clientPair = keyGen.generateKeyPair();
        clientP256dh = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(Utils.encode((ECPublicKey) clientPair.getPublic()));
        byte[] authBytes = new byte[16];
        new SecureRandom().nextBytes(authBytes);
        clientAuth = Base64.getUrlEncoder().withoutPadding().encodeToString(authBytes);

        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/fcm/send/test-sub", exchange -> {
            capturedMethod.set(exchange.getRequestMethod());
            capturedHeaders.set(exchange.getRequestHeaders());
            capturedBody.set(exchange.getRequestBody().readAllBytes());
            exchange.sendResponseHeaders(serverStatus, -1);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    private WebPushClientService createLocalClientService() {
        WebPushConfig config = new WebPushConfig();
        ReflectionTestUtils.setField(config, "publicKey", vapidPublicKey);
        ReflectionTestUtils.setField(config, "privateKey", vapidPrivateKey);
        ReflectionTestUtils.setField(config, "subject", "mailto:destek@whodatidols.com");
        ReflectionTestUtils.setField(config, "enabled", true);

        return new WebPushClientService(config) {
            @Override
            public void validateEndpoint(String endpoint) {
                assertNotNull(endpoint);
                assertTrue(endpoint.startsWith("http://127.0.0.1:"));
            }
        };
    }

    @Test
    void realCryptoAndHttpDispatch_SendsUrgencyHighTtl86400AndEncryptedBody() throws IOException {
        WebPushClientService clientService = createLocalClientService();
        String endpoint = "http://127.0.0.1:" + server.getAddress().getPort() + "/fcm/send/test-sub";
        String plaintext = "{\"title\":\"Stayberry\",\"body\":\"Merhaba Test Mesaji\"}";

        assertDoesNotThrow(() ->
                clientService.sendPush(endpoint, clientP256dh, clientAuth, plaintext, 86400));

        assertEquals("POST", capturedMethod.get());
        Headers headers = capturedHeaders.get();
        assertNotNull(headers);
        assertEquals("86400", headers.getFirst("TTL"));
        assertEquals("high", headers.getFirst("Urgency"));
        assertEquals("aes128gcm", headers.getFirst("Content-Encoding"));

        String authHeader = headers.getFirst("Authorization");
        assertNotNull(authHeader);
        assertTrue(authHeader.toLowerCase().startsWith("vapid "));
        assertTrue(authHeader.contains("t="));
        assertTrue(authHeader.contains("k="));

        byte[] ciphertext = capturedBody.get();
        assertNotNull(ciphertext);
        assertTrue(ciphertext.length > 0);
        String bodyAsString = new String(ciphertext, StandardCharsets.UTF_8);
        assertFalse(bodyAsString.contains("Merhaba Test Mesaji"), "Payload must be encrypted with AES-128-GCM");
    }

    @Test
    void realHttpErrorResponses_MapToExpiredAndTemporaryExceptions() {
        WebPushClientService clientService = createLocalClientService();
        String endpoint = "http://127.0.0.1:" + server.getAddress().getPort() + "/fcm/send/test-sub";

        serverStatus = 410;
        assertThrows(PushSubscriptionExpiredException.class, () ->
                clientService.sendPush(endpoint, clientP256dh, clientAuth, "{}", 86400));

        serverStatus = 503;
        assertThrows(PushTemporaryException.class, () ->
                clientService.sendPush(endpoint, clientP256dh, clientAuth, "{}", 86400));
    }

    @Test
    void outboxEnqueueAndRealCryptoDispatch_IncludesPngIconsAndMarksCompleted() throws Exception {
        PushSubscriptionRepository subRepo = mock(PushSubscriptionRepository.class);
        PersonRepository personRepo = mock(PersonRepository.class);
        MessageRepository msgRepo = mock(MessageRepository.class);
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        ObjectMapper objectMapper = new ObjectMapper();
        WebPushClientService clientService = createLocalClientService();

        WebPushOutboxService outboxService = new WebPushOutboxService(
                subRepo, clientService, personRepo, msgRepo, jdbcTemplate, objectMapper
        );

        UUID senderId = UUID.randomUUID();
        UUID receiverId = UUID.randomUUID();
        UUID messageId = UUID.randomUUID();
        UUID subId = UUID.randomUUID();
        String endpoint = "http://127.0.0.1:" + server.getAddress().getPort() + "/fcm/send/test-sub";

        Person receiver = new Person();
        receiver.setId(receiverId);
        receiver.setNickname("XEON");
        receiver.setBanned(false);

        Person sender = new Person();
        sender.setId(senderId);
        sender.setNickname("Stayberry");

        PushPreferences prefs = new PushPreferences();
        prefs.setAllowMessagePush(true);
        prefs.setAllowMessagePreview(true);

        PushSubscription sub = new PushSubscription();
        sub.setId(subId);
        sub.setUserId(receiverId);
        sub.setEndpoint(endpoint);
        sub.setP256dh(clientP256dh);
        sub.setAuth(clientAuth);
        sub.setActive(true);

        when(personRepo.findById(receiverId)).thenReturn(Optional.of(receiver));
        when(personRepo.findById(senderId)).thenReturn(Optional.of(sender));
        when(msgRepo.isBlocked(senderId, receiverId)).thenReturn(false);
        when(subRepo.getPreferences(receiverId)).thenReturn(prefs);
        when(subRepo.findActiveSubscriptionsByUserId(receiverId)).thenReturn(List.of(sub));

        outboxService.enqueueDirectMessageNotification(messageId, senderId, receiverId, "Selam, PC acilinca bu bildirim gelmeli!");

        ArgumentCaptor<String> payloadCaptor = ArgumentCaptor.forClass(String.class);
        verify(subRepo).enqueueOutboxTask(
                eq(subId),
                eq(receiverId),
                eq("DIRECT_MESSAGE"),
                eq(messageId.toString()),
                eq(receiverId + ":DM:" + messageId + ":" + subId),
                payloadCaptor.capture()
        );

        JsonNode payloadJson = objectMapper.readTree(payloadCaptor.getValue());
        assertEquals("Stayberry", payloadJson.get("title").asText());
        assertEquals("/elements/img/wdi-logo-notif.png", payloadJson.get("icon").asText());
        assertEquals("/elements/img/wdi-logo-notif.png", payloadJson.get("badge").asText());
        assertEquals("/messages?user=Stayberry", payloadJson.get("url").asText());

        PushOutboxTask task = new PushOutboxTask();
        task.setId(UUID.randomUUID());
        task.setSubscriptionId(subId);
        task.setUserId(receiverId);
        task.setEventType("DIRECT_MESSAGE");
        task.setPayload(payloadCaptor.getValue());
        task.setRetryCount(0);
        task.setMaxRetries(3);

        AtomicInteger pollCount = new AtomicInteger(0);
        when(subRepo.fetchPendingTasks(20)).thenAnswer(inv ->
                pollCount.getAndIncrement() == 0 ? List.of(task) : Collections.emptyList());
        when(subRepo.findSubscriptionById(subId)).thenReturn(Optional.of(sub));

        outboxService.processPendingOutbox();

        verify(subRepo).markTaskCompleted(task.getId());
        assertEquals("POST", capturedMethod.get());
        assertEquals("high", capturedHeaders.get().getFirst("Urgency"));
        assertEquals("86400", capturedHeaders.get().getFirst("TTL"));
    }
}
