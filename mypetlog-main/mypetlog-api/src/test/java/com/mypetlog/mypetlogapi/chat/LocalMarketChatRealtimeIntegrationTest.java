package com.mypetlog.mypetlogapi.chat;

import com.mypetlog.common.core.security.JwtTokenProvider;
import com.mypetlog.entity.embed.Money;
import com.mypetlog.entity.market.MarketProduct;
import com.mypetlog.entity.user.AuthToken;
import com.mypetlog.entity.user.Role;
import com.mypetlog.entity.user.UserRole;
import com.mypetlog.entity.user.Users;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.simp.broker.AbstractBrokerMessageHandler;
import org.springframework.messaging.simp.broker.SimpleBrokerMessageHandler;
import org.springframework.messaging.simp.stomp.*;
import org.springframework.messaging.simp.user.SimpUserRegistry;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.lang.reflect.Type;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** STOMP 실시간 전송: CONNECT 인증, SUBSCRIBE 권한, 커밋 후 메시지·읽음 이벤트. */
@EnabledIfEnvironmentVariable(named = "MYPETLOG_RUN_AUTH_TESTS", matches = "true")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.jpa.hibernate.ddl-auto=validate")
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
class LocalMarketChatRealtimeIntegrationTest {
    static {
        if (!"jdbc:mysql://127.0.0.1:13306/mypetlog_integration".equals(System.getenv("SPRING_DATASOURCE_URL")))
            throw new IllegalStateException("Dedicated DB required");
    }

    static final String ORIGIN = "http://127.0.0.1:5173";
    static final long WAIT = 10;

    @LocalServerPort int port;
    @Autowired EntityManager em;
    @Autowired JdbcTemplate db;
    @Autowired MockMvc mvc;
    @Autowired PlatformTransactionManager manager;
    @Autowired JwtTokenProvider jwt;
    @Autowired SimpUserRegistry userRegistry;
    @Autowired @Qualifier("simpleBrokerMessageHandler") AbstractBrokerMessageHandler broker;
    final ObjectMapper json = new ObjectMapper();
    final List<StompSession> sessions = new ArrayList<>();
    TransactionTemplate tx;
    WebSocketStompClient client;
    Long seller, buyer, outsider, product, roleId;
    String sellerEmail, buyerEmail, outsiderEmail, sellerToken, buyerToken, outsiderToken, revokedToken;

    @BeforeEach
    void fixture() {
        tx = new TransactionTemplate(manager);
        String suffix = UUID.randomUUID().toString();
        sellerEmail = "rt-seller-" + suffix + "@example.invalid";
        buyerEmail = "rt-buyer-" + suffix + "@example.invalid";
        outsiderEmail = "rt-outsider-" + suffix + "@example.invalid";
        String revokedEmail = "rt-revoked-" + suffix + "@example.invalid";
        tx.executeWithoutResult(s -> {
            var role = Role.builder().code("CHAT_RT_" + suffix.replace("-", "")).name("Synthetic chat role").build();
            em.persist(role);
            roleId = role.getId();
            var a = account(sellerEmail, "Synthetic seller", role);
            seller = a.getId();
            sellerToken = token(a, role, false);
            var b = account(buyerEmail, "Synthetic buyer", role);
            buyer = b.getId();
            buyerToken = token(b, role, false);
            var c = account(outsiderEmail, "Synthetic outsider", role);
            outsider = c.getId();
            outsiderToken = token(c, role, false);
            var d = account(revokedEmail, "Synthetic revoked", role);
            revokedToken = token(d, role, true);
            var p = MarketProduct.builder().seller(a).title("Synthetic realtime item").description("Synthetic body")
                    .price(new Money(new BigDecimal("12000"), "KRW")).conditionGrade("USED").status(MarketProduct.Status.ACTIVE).build();
            em.persist(p);
            product = p.getId();
        });
        client = new WebSocketStompClient(new StandardWebSocketClient());
    }

    Users account(String email, String nickname, Role role) {
        var u = Users.builder().email(email).nickname(nickname).enabled(true).locked(false).build();
        em.persist(u);
        em.persist(UserRole.builder().users(u).role(role).build());
        return u;
    }

    String token(Users u, Role role, boolean revoked) {
        String access = jwt.createAccessToken(u.getEmail(), List.of(role.getCode()));
        em.persist(AuthToken.builder().users(u).provider("internal").accessToken(access)
                .accessTokenExpiry(LocalDateTime.now().plusHours(1)).revoked(revoked).build());
        return access;
    }

    @AfterEach
    void cleanup() {
        for (StompSession s : sessions) {
            // The server closes the socket after an ERROR frame (e.g. a rejected SEND); that close can race isConnected().
            try {if (s.isConnected()) s.disconnect();}
            catch (org.springframework.messaging.MessageDeliveryException alreadyClosed) {/* nothing left to disconnect */}
        }
        client.stop();
        if (seller == null) return;
        tx.executeWithoutResult(s -> {
            String rooms = "SELECT id FROM chat_rooms WHERE room_code LIKE CONCAT('MKT-', ?, '-%')";
            db.update("DELETE FROM chat_messages WHERE room_id IN (SELECT id FROM (" + rooms + ") x)", product);
            db.update("DELETE FROM chat_participants WHERE room_id IN (SELECT id FROM (" + rooms + ") x)", product);
            db.update("DELETE FROM chat_rooms WHERE room_code LIKE CONCAT('MKT-', ?, '-%')", product);
            db.update("DELETE FROM market_product WHERE seller_id=?", seller);
            List<Long> ids = db.queryForList("SELECT user_id FROM user_roles WHERE role_id=?", Long.class, roleId);
            for (Long id : ids) {
                db.update("DELETE FROM auth_tokens WHERE user_id=?", id);
                db.update("DELETE FROM user_roles WHERE user_id=?", id);
                db.update("DELETE FROM users WHERE id=?", id);
            }
            db.update("DELETE FROM roles WHERE id=?", roleId);
        });
    }

    /** 수신 프레임을 목적지별 큐와 ERROR 큐에 모은다. */
    static class Recorder extends StompSessionHandlerAdapter {
        final BlockingQueue<String> errors = new LinkedBlockingQueue<>();
        final Map<String, BlockingQueue<String>> frames = new ConcurrentHashMap<>();

        BlockingQueue<String> of(String destination) {
            return frames.computeIfAbsent(destination, d -> new LinkedBlockingQueue<>());
        }

        StompFrameHandler handler(String destination) {
            return new StompFrameHandler() {
                @Override public Type getPayloadType(StompHeaders headers) { return byte[].class; }
                @Override public void handleFrame(StompHeaders headers, Object payload) {
                    of(destination).add(new String((byte[]) payload, java.nio.charset.StandardCharsets.UTF_8));
                }
            };
        }

        @Override public Type getPayloadType(StompHeaders headers) { return byte[].class; }

        @Override public void handleFrame(StompHeaders headers, Object payload) {
            errors.add(headers.getFirst("message") == null ? "ERROR" : headers.getFirst("message"));
        }

        @Override public void handleTransportError(StompSession session, Throwable exception) {
            errors.add("transport:" + exception.getClass().getSimpleName());
        }
    }

    CompletableFuture<StompSession> connect(String bearer, Recorder recorder) {
        WebSocketHttpHeaders handshake = new WebSocketHttpHeaders();
        handshake.setOrigin(ORIGIN);
        StompHeaders connect = new StompHeaders();
        if (bearer != null) connect.add(HttpHeaders.AUTHORIZATION, bearer);
        return client.connectAsync("ws://127.0.0.1:" + port + "/ws/chat", handshake, connect, recorder);
    }

    StompSession connected(String token, Recorder recorder) throws Exception {
        StompSession session = connect("Bearer " + token, recorder).get(WAIT, TimeUnit.SECONDS);
        sessions.add(session);
        return session;
    }

    void assertRejected(CompletableFuture<StompSession> future, Recorder recorder) throws Exception {
        assertNotNull(recorder.errors.poll(WAIT, TimeUnit.SECONDS), "Server should reply with ERROR or close");
        boolean connected = false;
        try {
            StompSession s = future.get(2, TimeUnit.SECONDS);
            connected = s.isConnected();
        } catch (ExecutionException | TimeoutException expected) {
            // 연결이 성립하지 않았다.
        }
        assertFalse(connected, "Rejected CONNECT must not leave a connected session");
    }

    /** 브로커가 해당 목적지 구독을 실제로 등록할 때까지 기다린다(단순 브로커는 RECEIPT를 지원하지 않는다). */
    void awaitBrokerSubscription(String brokerDestination) throws InterruptedException {
        var registry = ((SimpleBrokerMessageHandler) broker).getSubscriptionRegistry();
        var accessor = SimpMessageHeaderAccessor.create(SimpMessageType.MESSAGE);
        accessor.setDestination(brokerDestination);
        var probe = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(WAIT);
        while (registry.findSubscriptions(probe).isEmpty()) {
            if (System.nanoTime() > deadline) fail("Subscription was not registered: " + brokerDestination);
            Thread.sleep(20);
        }
    }

    void awaitUserQueue(String email) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(WAIT);
        while (true) {
            var user = userRegistry.getUser(email);
            if (user != null) {
                for (var session : user.getSessions()) {
                    if (session.getSubscriptions().stream().anyMatch(s -> "/user/queue/chat".equals(s.getDestination()))) {
                        awaitBrokerSubscription("/queue/chat-user" + session.getId());
                        return;
                    }
                }
            }
            if (System.nanoTime() > deadline) fail("User queue subscription was not registered");
            Thread.sleep(20);
        }
    }

    MvcResult call(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request, String email) throws Exception {
        return mvc.perform(request.with(user(email).roles("USER"))).andReturn();
    }

    String open() throws Exception {
        var result = call(post("/api/chat/market/products/" + product + "/room"), buyerEmail);
        assertEquals(200, result.getResponse().getStatus());
        return json.readTree(result.getResponse().getContentAsString()).path("data").path("roomCode").asString();
    }

    JsonNode send(String code, String email, String clientId, String content) throws Exception {
        String body = json.writeValueAsString(Map.of("clientMessageId", clientId, "content", content));
        var result = call(post("/api/chat/market/rooms/" + code + "/messages").contentType(MediaType.APPLICATION_JSON).content(body), email);
        assertEquals(200, result.getResponse().getStatus());
        return json.readTree(result.getResponse().getContentAsString()).path("data");
    }

    JsonNode next(Recorder recorder, String destination) throws Exception {
        String raw = recorder.of(destination).poll(WAIT, TimeUnit.SECONDS);
        assertNotNull(raw, "No frame on " + destination);
        return json.readTree(raw);
    }

    @Test
    void connectWithoutValidBearerIsRejected() throws Exception {
        for (String bearer : Arrays.asList(null, "Bearer not-a-jwt", "Bearer " + revokedToken,
                "Bearer " + jwt.createAccessToken(buyerEmail, List.of("USER")))) {
            // 마지막 값은 서명은 유효하지만 저장되지 않은(발급 기록이 없는) 토큰이다.
            Recorder recorder = new Recorder();
            assertRejected(connect(bearer, recorder), recorder);
        }
    }

    @Test
    void handshakeFromOtherOriginIsRejected() {
        WebSocketHttpHeaders handshake = new WebSocketHttpHeaders();
        handshake.setOrigin("http://evil.example.invalid");
        StompHeaders connect = new StompHeaders();
        connect.add(HttpHeaders.AUTHORIZATION, "Bearer " + buyerToken);
        var future = client.connectAsync("ws://127.0.0.1:" + port + "/ws/chat", handshake, connect, new Recorder());
        assertThrows(ExecutionException.class, () -> future.get(WAIT, TimeUnit.SECONDS));
    }

    @Test
    void nonParticipantAndWildcardSubscriptionsAreRejected() throws Exception {
        String code = open();
        Recorder outsiderRecorder = new Recorder();
        StompSession intruder = connected(outsiderToken, outsiderRecorder);
        intruder.subscribe("/topic/chat/market/" + code, outsiderRecorder.handler("room"));
        assertNotNull(outsiderRecorder.errors.poll(WAIT, TimeUnit.SECONDS), "Outsider subscription must be rejected");

        Recorder wildcard = new Recorder();
        connected(buyerToken, wildcard).subscribe("/topic/chat/market/*", wildcard.handler("all"));
        assertNotNull(wildcard.errors.poll(WAIT, TimeUnit.SECONDS), "Wildcard subscription must be rejected");

        Recorder other = new Recorder();
        connected(buyerToken, other).subscribe("/user/" + sellerEmail + "/queue/chat", other.handler("spy"));
        assertNotNull(other.errors.poll(WAIT, TimeUnit.SECONDS), "Another user's queue must be rejected");

        // 거부된 연결은 이후 메시지를 받지 못한다.
        send(code, buyerEmail, "rt-msg-outsider1", "Private hello");
        assertNull(outsiderRecorder.of("room").poll(1, TimeUnit.SECONDS));
    }

    @Test
    void stompSendIsRejected() throws Exception {
        String code = open();
        Recorder recorder = new Recorder();
        StompSession session = connected(buyerToken, recorder);
        session.send("/topic/chat/market/" + code, "{\"type\":\"MESSAGE\"}".getBytes());
        assertNotNull(recorder.errors.poll(WAIT, TimeUnit.SECONDS), "Client SEND must be rejected");
    }

    @Test
    void committedMessageReachesCounterpartOnceAndUpdatesChatList() throws Exception {
        String code = open();
        Recorder sellerRecorder = new Recorder();
        StompSession sellerSession = connected(sellerToken, sellerRecorder);
        sellerSession.subscribe("/topic/chat/market/" + code, sellerRecorder.handler("room"));
        sellerSession.subscribe("/user/queue/chat", sellerRecorder.handler("list"));
        awaitBrokerSubscription("/topic/chat/market/" + code);
        awaitUserQueue(sellerEmail);

        JsonNode sent = send(code, buyerEmail, "rt-msg-first01", "Is this available?");
        JsonNode event = next(sellerRecorder, "room");
        assertEquals("MESSAGE", event.path("type").asString());
        assertEquals(code, event.path("roomCode").asString());
        assertEquals(sent.path("id").asLong(), event.path("message").path("id").asLong());
        assertEquals(buyer.longValue(), event.path("message").path("senderId").asLong());
        assertEquals("Is this available?", event.path("message").path("content").asString());
        assertEquals("rt-msg-first01", event.path("message").path("clientMessageId").asString());
        assertFalse(event.path("message").path("mine").asBoolean());
        assertEquals(sent.path("createdAt").asString(), event.path("message").path("createdAt").asString(),
                "STOMP payload must use the same date format as REST");

        JsonNode list = next(sellerRecorder, "list");
        assertEquals("MESSAGE", list.path("type").asString());
        assertEquals(code, list.path("roomCode").asString());
        assertEquals(1, list.path("unreadCount").asLong());
        assertEquals(sent.path("id").asLong(), list.path("lastMessage").path("id").asLong());
        assertFalse(list.path("lastMessage").path("mine").asBoolean());

        // 같은 clientMessageId 재전송은 저장도 재발행도 하지 않는다.
        assertEquals(sent.path("id").asLong(), send(code, buyerEmail, "rt-msg-first01", "Is this available?").path("id").asLong());
        assertNull(sellerRecorder.of("room").poll(1, TimeUnit.SECONDS), "Idempotent resend must not be republished");
        assertNull(sellerRecorder.of("list").poll(200, TimeUnit.MILLISECONDS));
    }

    @Test
    void readEventReachesSenderAfterRecipientReads() throws Exception {
        String code = open();
        send(code, buyerEmail, "rt-read-00001", "First");
        send(code, buyerEmail, "rt-read-00002", "Second");
        Recorder buyerRecorder = new Recorder();
        StompSession buyerSession = connected(buyerToken, buyerRecorder);
        buyerSession.subscribe("/topic/chat/market/" + code, buyerRecorder.handler("room"));
        buyerSession.subscribe("/user/queue/chat", buyerRecorder.handler("list"));
        awaitBrokerSubscription("/topic/chat/market/" + code);
        awaitUserQueue(buyerEmail);

        var result = call(post("/api/chat/market/rooms/" + code + "/read"), sellerEmail);
        assertEquals(2, json.readTree(result.getResponse().getContentAsString()).path("data").path("updated").asInt());
        JsonNode event = next(buyerRecorder, "room");
        assertEquals("READ", event.path("type").asString());
        assertEquals(code, event.path("roomCode").asString());
        assertEquals(seller.longValue(), event.path("readerId").asLong());
        assertEquals(2, event.path("count").asInt());
        assertFalse(event.path("readAt").isMissingNode() || event.path("readAt").isNull());

        JsonNode list = next(buyerRecorder, "list");
        assertEquals("READ", list.path("type").asString());
        assertEquals(0, list.path("unreadCount").asLong());
        assertTrue(list.path("lastMessage").path("mine").asBoolean());
        assertEquals("Second", list.path("lastMessage").path("content").asString());

        // 읽을 것이 없으면 이벤트를 내지 않는다.
        call(post("/api/chat/market/rooms/" + code + "/read"), sellerEmail);
        assertNull(buyerRecorder.of("room").poll(1, TimeUnit.SECONDS));
    }
}
