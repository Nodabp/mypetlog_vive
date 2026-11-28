package com.mypetlog.mypetlogapi.chat;

import com.mypetlog.entity.embed.Money;
import com.mypetlog.entity.market.MarketProduct;
import com.mypetlog.entity.user.Users;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

@EnabledIfEnvironmentVariable(named = "MYPETLOG_RUN_AUTH_TESTS", matches = "true")
@SpringBootTest(properties = "spring.jpa.hibernate.ddl-auto=validate")
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
class LocalMarketChatIntegrationTest {
    static {
        if (!"jdbc:mysql://127.0.0.1:13306/mypetlog_integration".equals(System.getenv("SPRING_DATASOURCE_URL")))
            throw new IllegalStateException("Dedicated DB required");
    }

    @Autowired EntityManager em;
    @Autowired JdbcTemplate db;
    @Autowired MockMvc mvc;
    @Autowired PlatformTransactionManager manager;
    final ObjectMapper json = new ObjectMapper();
    TransactionTemplate tx;
    Long seller, buyer, outsider, product, soldProduct, hiddenProduct;
    String sellerEmail, buyerEmail, outsiderEmail;

    @BeforeEach
    void fixture() {
        tx = new TransactionTemplate(manager);
        String suffix = UUID.randomUUID().toString();
        sellerEmail = "chat-seller-" + suffix + "@example.invalid";
        buyerEmail = "chat-buyer-" + suffix + "@example.invalid";
        outsiderEmail = "chat-outsider-" + suffix + "@example.invalid";
        tx.executeWithoutResult(s -> {
            var a = account(sellerEmail, "Synthetic seller");
            seller = a.getId();
            buyer = account(buyerEmail, "Synthetic buyer").getId();
            outsider = account(outsiderEmail, "Synthetic outsider").getId();
            product = item(a, MarketProduct.Status.ACTIVE).getId();
            soldProduct = item(a, MarketProduct.Status.SOLD).getId();
            hiddenProduct = item(a, MarketProduct.Status.HIDDEN).getId();
        });
    }

    Users account(String email, String nickname) {
        var u = Users.builder().email(email).nickname(nickname).enabled(true).locked(false).build();
        em.persist(u);
        return u;
    }

    MarketProduct item(Users owner, MarketProduct.Status status) {
        var p = MarketProduct.builder().seller(owner).title("Synthetic chat item").description("Synthetic body")
                .price(new Money(new BigDecimal("12000"), "KRW")).conditionGrade("USED").status(status).build();
        em.persist(p);
        return p;
    }

    @AfterEach
    void cleanup() {
        if (seller == null) return;
        tx.executeWithoutResult(s -> {
            String rooms = "SELECT id FROM chat_rooms WHERE room_code LIKE CONCAT('MKT-', ?, '-%')";
            for (Long item : List.of(product, soldProduct, hiddenProduct)) {
                db.update("DELETE FROM chat_messages WHERE room_id IN (SELECT id FROM (" + rooms + ") x)", item);
                db.update("DELETE FROM chat_participants WHERE room_id IN (SELECT id FROM (" + rooms + ") x)", item);
                db.update("DELETE FROM chat_rooms WHERE room_code LIKE CONCAT('MKT-', ?, '-%')", item);
            }
            db.update("DELETE FROM market_product WHERE seller_id=?", seller);
            db.update("DELETE FROM users WHERE id IN (?,?,?)", seller, buyer, outsider);
        });
    }

    MvcResult call(MockHttpServletRequestBuilder request, String email) throws Exception {
        return mvc.perform(email == null ? request : request.with(user(email).roles("USER"))).andReturn();
    }

    JsonNode data(MvcResult result) throws Exception {
        return json.readTree(result.getResponse().getContentAsString()).path("data");
    }

    String open(Long productId, String email) throws Exception {
        var result = call(post("/api/chat/market/products/" + productId + "/room"), email);
        assertEquals(200, result.getResponse().getStatus());
        return data(result).path("roomCode").asString();
    }

    MvcResult send(String code, String email, String clientId, String content) throws Exception {
        String body = json.writeValueAsString(Map.of("clientMessageId", clientId, "content", content));
        return call(post("/api/chat/market/rooms/" + code + "/messages").contentType(MediaType.APPLICATION_JSON).content(body), email);
    }

    int roomCount() {
        return db.queryForObject("SELECT COUNT(*) FROM chat_rooms WHERE room_code=?", Integer.class, "MKT-" + product + "-" + buyer);
    }

    @Test
    void chatRoutesRequireLogin() throws Exception {
        assertEquals(401, call(get("/api/chat/market/rooms"), null).getResponse().getStatus());
        assertEquals(401, call(post("/api/chat/market/products/" + product + "/room"), null).getResponse().getStatus());
        assertEquals(401, call(get("/api/chat/market/rooms/MKT-" + product + "-" + buyer + "/messages"), null).getResponse().getStatus());
    }

    @Test
    void buyerOpensOneRoomWithSellerAndReopeningReturnsIt() throws Exception {
        String code = open(product, buyerEmail);
        assertEquals("MKT-" + product + "-" + buyer, code);
        assertEquals(code, open(product, buyerEmail));
        assertEquals(1, roomCount());
        assertEquals(2, db.queryForObject("SELECT COUNT(*) FROM chat_participants p JOIN chat_rooms r ON r.id=p.room_id WHERE r.room_code=?", Integer.class, code));
        var room = data(call(get("/api/chat/market/rooms/" + code), sellerEmail));
        assertEquals("SELLER", room.path("myRole").asString());
        assertEquals(buyer.longValue(), room.path("counterpart").path("userId").asLong());
        assertEquals(product.longValue(), room.path("product").path("id").asLong());
    }

    @Test
    void concurrentOpensCreateOneRoom() throws Exception {
        var pool = Executors.newFixedThreadPool(2);
        var start = new CountDownLatch(1);
        try {
            Callable<Integer> request = () -> { start.await(); return call(post("/api/chat/market/products/" + product + "/room"), buyerEmail).getResponse().getStatus(); };
            var first = pool.submit(request);
            var second = pool.submit(request);
            start.countDown();
            assertEquals(200, first.get(30, TimeUnit.SECONDS));
            assertEquals(200, second.get(30, TimeUnit.SECONDS));
            assertEquals(1, roomCount());
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void sellerCannotOpenOwnProductAndUnavailableProductsAreRejected() throws Exception {
        assertEquals(403, call(post("/api/chat/market/products/" + product + "/room"), sellerEmail).getResponse().getStatus());
        assertEquals(409, call(post("/api/chat/market/products/" + soldProduct + "/room"), buyerEmail).getResponse().getStatus());
        assertEquals(404, call(post("/api/chat/market/products/" + hiddenProduct + "/room"), buyerEmail).getResponse().getStatus());
        assertEquals(404, call(post("/api/chat/market/products/999999999999/room"), buyerEmail).getResponse().getStatus());
    }

    @Test
    void outsiderCannotSeeOrUseRoom() throws Exception {
        String code = open(product, buyerEmail);
        assertEquals(200, send(code, buyerEmail, "client-msg-0001", "Private hello").getResponse().getStatus());
        assertEquals(404, call(get("/api/chat/market/rooms/" + code), outsiderEmail).getResponse().getStatus());
        assertEquals(404, call(get("/api/chat/market/rooms/" + code + "/messages"), outsiderEmail).getResponse().getStatus());
        assertEquals(404, send(code, outsiderEmail, "client-msg-0002", "Intrusion").getResponse().getStatus());
        assertEquals(404, call(post("/api/chat/market/rooms/" + code + "/read"), outsiderEmail).getResponse().getStatus());
        assertEquals(0, data(call(get("/api/chat/market/rooms"), outsiderEmail)).path("totalElements").asInt());
        assertEquals(404, call(get("/api/chat/market/rooms/MKT-" + product + "-" + outsider), outsiderEmail).getResponse().getStatus());
    }

    @Test
    void resendingSameClientMessageIdStoresOnce() throws Exception {
        String code = open(product, buyerEmail);
        var first = data(send(code, buyerEmail, "client-msg-dup1", "Is this available?"));
        var second = data(send(code, buyerEmail, "client-msg-dup1", "Is this available?"));
        assertEquals(first.path("id").asLong(), second.path("id").asLong());
        assertTrue(first.path("mine").asBoolean());
        assertEquals(1, db.queryForObject("SELECT COUNT(*) FROM chat_messages m JOIN chat_rooms r ON r.id=m.room_id WHERE r.room_code=?", Integer.class, code));
        // 다른 참여자는 같은 clientMessageId를 써도 별도 메시지다.
        assertNotEquals(first.path("id").asLong(), data(send(code, sellerEmail, "client-msg-dup1", "Yes")).path("id").asLong());
    }

    @Test
    void cursorPagingReturnsAscendingSlices() throws Exception {
        String code = open(product, buyerEmail);
        List<Long> ids = new ArrayList<>();
        for (int i = 1; i <= 5; i++) ids.add(data(send(code, i % 2 == 0 ? sellerEmail : buyerEmail, "client-page-000" + i, "Message " + i)).path("id").asLong());
        String base = "/api/chat/market/rooms/" + code + "/messages";
        var latest = data(call(get(base).param("size", "2"), buyerEmail));
        assertEquals(List.of(ids.get(3), ids.get(4)), idsOf(latest));
        assertTrue(latest.path("hasMore").asBoolean());
        var older = data(call(get(base).param("size", "2").param("before", String.valueOf(ids.get(3))), buyerEmail));
        assertEquals(List.of(ids.get(1), ids.get(2)), idsOf(older));
        var oldest = data(call(get(base).param("size", "2").param("before", String.valueOf(ids.get(1))), buyerEmail));
        assertEquals(List.of(ids.get(0)), idsOf(oldest));
        assertFalse(oldest.path("hasMore").asBoolean());
        var catchUp = data(call(get(base).param("size", "10").param("after", String.valueOf(ids.get(2))), sellerEmail));
        assertEquals(List.of(ids.get(3), ids.get(4)), idsOf(catchUp));
        assertFalse(catchUp.path("hasMore").asBoolean());
    }

    List<Long> idsOf(JsonNode slice) {
        List<Long> ids = new ArrayList<>();
        slice.path("messages").forEach(m -> ids.add(m.path("id").asLong()));
        return ids;
    }

    @Test
    void unreadCountsAndReadMarkingFollowRecipient() throws Exception {
        String code = open(product, buyerEmail);
        send(code, buyerEmail, "client-read-0001", "First");
        send(code, buyerEmail, "client-read-0002", "Second");
        var sellerRooms = data(call(get("/api/chat/market/rooms"), sellerEmail));
        assertEquals(1, sellerRooms.path("totalElements").asInt());
        var room = sellerRooms.path("content").get(0);
        assertEquals(2, room.path("unreadCount").asLong());
        assertEquals("Second", room.path("lastMessage").path("content").asString());
        assertEquals(0, data(call(get("/api/chat/market/rooms/" + code), buyerEmail)).path("unreadCount").asLong());
        // 보낸 사람이 읽음 처리해도 자기 메시지는 바뀌지 않는다.
        assertEquals(0, data(call(post("/api/chat/market/rooms/" + code + "/read"), buyerEmail)).path("updated").asInt());
        assertEquals(2, data(call(post("/api/chat/market/rooms/" + code + "/read"), sellerEmail)).path("updated").asInt());
        assertEquals(0, data(call(get("/api/chat/market/rooms/" + code), sellerEmail)).path("unreadCount").asLong());
        assertEquals(0, db.queryForObject("SELECT COUNT(*) FROM chat_messages m JOIN chat_rooms r ON r.id=m.room_id WHERE r.room_code=? AND m.read_at IS NULL", Integer.class, code));
    }

    @Test
    void invalidInputsReturn400() throws Exception {
        String code = open(product, buyerEmail);
        assertEquals(400, send(code, buyerEmail, "client-bad-0001", "   ").getResponse().getStatus());
        assertEquals(400, send(code, buyerEmail, "client-bad-0002", "a".repeat(1001)).getResponse().getStatus());
        assertEquals(400, send(code, buyerEmail, "short", "Hello").getResponse().getStatus());
        assertEquals(400, send(code, buyerEmail, "bad id with spaces", "Hello").getResponse().getStatus());
        assertEquals(400, call(post("/api/chat/market/rooms/" + code + "/messages").contentType(MediaType.APPLICATION_JSON).content("{"), buyerEmail).getResponse().getStatus());
        String base = "/api/chat/market/rooms/" + code + "/messages";
        assertEquals(400, call(get(base).param("size", "101"), buyerEmail).getResponse().getStatus());
        assertEquals(400, call(get(base).param("before", "5").param("after", "1"), buyerEmail).getResponse().getStatus());
        assertEquals(400, call(get(base).param("before", "abc"), buyerEmail).getResponse().getStatus());
        assertEquals(400, call(get("/api/chat/market/rooms").param("size", "0"), buyerEmail).getResponse().getStatus());
        assertEquals(0, db.queryForObject("SELECT COUNT(*) FROM chat_messages m JOIN chat_rooms r ON r.id=m.room_id WHERE r.room_code=?", Integer.class, code));
    }
}
