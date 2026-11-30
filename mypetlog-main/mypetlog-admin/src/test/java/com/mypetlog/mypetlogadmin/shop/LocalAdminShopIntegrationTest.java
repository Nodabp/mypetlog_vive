package com.mypetlog.mypetlogadmin.shop;

import com.mypetlog.entity.embed.Money;
import com.mypetlog.entity.shop.*;
import com.mypetlog.entity.shop.mapped.ShopStockHistory;
import com.mypetlog.entity.support.Vendor;
import com.mypetlog.entity.user.*;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.Pattern;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Admin shop operations against the dedicated local integration DB (design section 9, S2 tests). */
@EnabledIfEnvironmentVariable(named = "MYPETLOG_RUN_AUTH_TESTS", matches = "true")
@SpringBootTest(properties = "spring.jpa.hibernate.ddl-auto=validate")
@AutoConfigureMockMvc
class LocalAdminShopIntegrationTest {
    static {
        if (!"jdbc:mysql://127.0.0.1:13306/mypetlog_integration".equals(System.getenv("SPRING_DATASOURCE_URL")))
            throw new IllegalStateException("Admin shop tests require the dedicated local DB");
    }
    @Autowired MockMvc mvc;
    @Autowired EntityManager em;
    @Autowired JdbcTemplate db;
    @Autowired PasswordEncoder encoder;
    @Autowired PlatformTransactionManager transactions;
    private Users admin, buyer;
    private Vendor vendor;
    private ShopCategory category;
    private ShopProduct product;
    private ShopOrder order;
    private Role ownedRole;
    private MockHttpSession session;
    private final List<Long> createdProducts = new ArrayList<>();

    private TransactionTemplate tx() {return new TransactionTemplate(transactions);}

    @BeforeEach void prepare() throws Exception {
        var suffix = UUID.randomUUID().toString().replace("-", "");
        String password = "Synthetic-shop!" + suffix;
        tx().executeWithoutResult(status -> {
            admin = Users.builder().email("admin-shop-" + suffix + "@example.invalid").nickname("Synthetic shop admin")
                    .passwordHash(encoder.encode(password)).enabled(true).locked(false).build();
            buyer = Users.builder().email("buyer-shop-" + suffix + "@example.invalid").nickname("Synthetic buyer")
                    .enabled(true).locked(false).build();
            em.persist(admin); em.persist(buyer);
            var roles = em.createQuery("select r from Role r where r.code='ADMIN'", Role.class).getResultList();
            Role role;
            if (roles.isEmpty()) {role = Role.builder().code("ADMIN").name("Synthetic admin role").build(); em.persist(role); ownedRole = role;}
            else role = roles.get(0);
            em.persist(UserRole.builder().users(admin).role(role).build());
            vendor = Vendor.builder().name("Synthetic shop vendor " + suffix).type("SHOP").approved(true).build(); em.persist(vendor);
            category = ShopCategory.builder().name("Synthetic category " + suffix).active(true).build(); em.persist(category);
            product = ShopProduct.builder().vendor(vendor).category(category).name("Synthetic product " + suffix)
                    .price(new Money(new BigDecimal("100"), "KRW")).stock(10).active(true).build(); em.persist(product);
            order = ShopOrder.builder().users(buyer).status(ShopOrder.Status.PAID).usedPoint(0L).receiverName("Synthetic recipient")
                    .totalAmount(new Money(new BigDecimal("200"), "KRW")).discountAmount(new Money(BigDecimal.ZERO, "KRW")).build();
            em.persist(order);
            em.persist(ShopOrderItem.builder().order(order).product(product).quantity(2).unitPrice(new Money(new BigDecimal("100"), "KRW")).build());
            em.persist(ShopPaymentLog.builder().order(order).method("TOSS").status("PAID").pgTransactionId("synthetic-key").rawPayload("{}").build());
            em.persist(ShopStockHistory.builder().product(product).changeQty(-2).reason("ORDER_" + order.getId()).changedBy(buyer).build());
        });
        var page = mvc.perform(get("/login")).andExpect(status().isOk()).andReturn();
        var initial = (MockHttpSession) page.getRequest().getSession(false);
        var result = mvc.perform(post("/login").session(initial).param("_csrf", token(page))
                .param("username", admin.getEmail()).param("password", password)).andExpect(redirectedUrl("/")).andReturn();
        session = (MockHttpSession) result.getRequest().getSession(false);
    }

    @AfterEach void cleanup() {
        if (session != null && !session.isInvalid()) session.invalidate();
        var products = new ArrayList<>(createdProducts);
        if (product != null) products.add(product.getId());
        if (admin != null) db.update("DELETE FROM admin_commands WHERE requested_by=?", admin.getId());
        if (admin != null) db.update("DELETE FROM admin_action_logs WHERE performed_by=?", admin.getId());
        for (Long id : products) {
            db.update("DELETE FROM shop_stock_history WHERE product_id=?", id);
            db.update("DELETE FROM shop_product_options WHERE product_id=?", id);
        }
        if (order != null) {
            db.update("DELETE FROM shop_payment_cancellations WHERE order_id=?", order.getId());
            db.update("DELETE FROM shop_payment_logs WHERE order_id=?", order.getId());
            db.update("DELETE FROM shop_order_items WHERE order_id=?", order.getId());
            db.update("DELETE FROM shop_orders WHERE id=?", order.getId());
        }
        for (Long id : products) db.update("DELETE FROM shop_products WHERE id=?", id);
        if (category != null) db.update("DELETE FROM shop_categories WHERE id=?", category.getId());
        if (vendor != null) db.update("DELETE FROM vendor WHERE id=?", vendor.getId());
        if (admin != null && buyer != null) {
            db.update("DELETE FROM user_roles WHERE user_id IN (?,?)", admin.getId(), buyer.getId());
            db.update("DELETE FROM users WHERE id IN (?,?)", admin.getId(), buyer.getId());
        }
        if (ownedRole != null) db.update("DELETE FROM roles WHERE id=?", ownedRole.getId());
    }

    private static String token(MvcResult page) throws Exception {
        var matcher = Pattern.compile("<input[^>]*name=\"_csrf\"[^>]*value=\"([^\"]+)\"").matcher(page.getResponse().getContentAsString());
        assertTrue(matcher.find(), "Rendered page must contain a CSRF token");
        return matcher.group(1);
    }
    private MvcResult page(String path) throws Exception {return mvc.perform(get(path).session(session)).andExpect(status().isOk()).andReturn();}
    private ShopOrder reloadOrder() {return tx().execute(s -> em.find(ShopOrder.class, order.getId()));}
    private int stock() {return db.queryForObject("SELECT stock FROM shop_products WHERE id=?", Integer.class, product.getId());}
    private long logs() {return db.queryForObject("SELECT count(*) FROM admin_action_logs WHERE performed_by=?", Long.class, admin.getId());}
    private String orderPath() {return "/admin/shop/orders/" + order.getId();}
    private MvcResult advance(String expected, String... tracking) throws Exception {
        var request = post(orderPath() + "/status").session(session).with(csrf()).param("expected", expected);
        if (tracking.length == 2) request = request.param("courier", tracking[0]).param("trackingNumber", tracking[1]);
        return mvc.perform(request).andReturn();
    }

    @Test void anonymousAndMissingCsrfAreRejected() throws Exception {
        mvc.perform(get("/admin/shop/orders")).andExpect(status().is3xxRedirection());
        mvc.perform(post(orderPath() + "/status").session(session).param("expected", "PAID")).andExpect(status().isForbidden());
        mvc.perform(post("/admin/shop/products/" + product.getId() + "/stock").session(session).param("reason", "RESTOCK").param("delta", "5"))
                .andExpect(status().isForbidden());
        assertEquals(ShopOrder.Status.PAID, reloadOrder().getStatus());
        assertEquals(10, stock());
        assertEquals(0, logs());
    }

    @Test void listAndDetailPagesRender() throws Exception {
        page("/admin/shop/products").getResponse();
        mvc.perform(get("/admin/shop/products").session(session).param("sort", "LOW_STOCK").param("q", "Synthetic product"))
                .andExpect(status().isOk()).andExpect(content().string(containsString(product.getName())));
        mvc.perform(get("/admin/shop/orders").session(session).param("status", "PAID").param("orderId", "mypetlog1234567890_" + order.getId()))
                .andExpect(status().isOk()).andExpect(content().string(containsString("Synthetic recipient")));
        mvc.perform(get(orderPath()).session(session)).andExpect(status().isOk()).andExpect(content().string(containsString("PACKING")));
        page("/admin/shop/products/" + product.getId());
        page("/admin/shop/products/new");
        page("/admin/action-logs");
        mvc.perform(get("/admin/shop/orders/999999999").session(session)).andExpect(status().isNotFound());
    }

    @Test void productCreateEditAndAuditedStockAdjustment() throws Exception {
        var form = page("/admin/shop/products/new");
        var created = mvc.perform(post("/admin/shop/products/new").session(session).param("_csrf", token(form))
                        .param("name", "<b>Synthetic created</b>").param("price", "1500").param("categoryId", category.getId().toString())
                        .param("vendorId", vendor.getId().toString()).param("active", "true").param("initialStock", "7")
                        .param("options[0].name", "Large").param("options[0].priceDiff", "500").param("options[0].active", "true")
                        .param("options[1].name", "").param("stock", "99999"))
                .andExpect(status().is3xxRedirection()).andReturn();
        var location = created.getResponse().getRedirectedUrl();
        long id = Long.parseLong(location.substring(location.lastIndexOf('/') + 1));
        createdProducts.add(id);
        assertEquals(7, db.queryForObject("SELECT stock FROM shop_products WHERE id=?", Integer.class, id));
        assertEquals(1, db.queryForObject("SELECT count(*) FROM shop_product_options WHERE product_id=?", Integer.class, id));
        assertEquals("ADMIN_RESTOCK", db.queryForObject("SELECT reason FROM shop_stock_history WHERE product_id=?", String.class, id));
        mvc.perform(get("/admin/shop/products/" + id).session(session)).andExpect(content().string(containsString("&lt;b&gt;Synthetic created&lt;/b&gt;")));

        var optionId = db.queryForObject("SELECT id FROM shop_product_options WHERE product_id=?", Long.class, id);
        mvc.perform(post("/admin/shop/products/" + id + "/edit").session(session).with(csrf())
                        .param("name", "Synthetic edited").param("price", "1700").param("categoryId", category.getId().toString())
                        .param("vendorId", vendor.getId().toString()).param("active", "false")
                        .param("options[0].id", optionId.toString()).param("options[0].name", "Large").param("options[0].priceDiff", "600"))
                .andExpect(status().is3xxRedirection());
        assertEquals("Synthetic edited", db.queryForObject("SELECT name FROM shop_products WHERE id=?", String.class, id));
        assertFalse(db.queryForObject("SELECT active FROM shop_products WHERE id=?", Boolean.class, id));
        assertEquals(7, db.queryForObject("SELECT stock FROM shop_products WHERE id=?", Integer.class, id));

        // Another product's option id is never editable through this product.
        var foreign = tx().execute(s -> {var o = ShopProductOption.builder().product(em.find(ShopProduct.class, product.getId())).name("Foreign")
                .priceDiff(new Money(BigDecimal.ZERO, "KRW")).stock(0).active(true).build(); em.persist(o); return o.getId();});
        mvc.perform(post("/admin/shop/products/" + id + "/edit").session(session).with(csrf())
                        .param("name", "Synthetic edited").param("price", "1700").param("categoryId", category.getId().toString())
                        .param("vendorId", vendor.getId().toString()).param("options[0].id", foreign.toString())
                        .param("options[0].name", "Hijacked").param("options[0].priceDiff", "1"))
                .andExpect(status().isBadRequest());
        assertEquals("Foreign", db.queryForObject("SELECT name FROM shop_product_options WHERE id=?", String.class, foreign));

        mvc.perform(post("/admin/shop/products/new").session(session).with(csrf()).param("name", "").param("price", "-1"))
                .andExpect(status().isBadRequest());
        assertEquals(2, logs());
    }

    @Test void stockAdjustmentRejectsNegativeResultsAndKeepsPaymentRecords() throws Exception {
        var view = page("/admin/shop/products/" + product.getId());
        mvc.perform(post("/admin/shop/products/" + product.getId() + "/stock").session(session).param("_csrf", token(view))
                .param("reason", "DAMAGE").param("delta", "-3")).andExpect(status().is3xxRedirection());
        assertEquals(7, stock());
        mvc.perform(post("/admin/shop/products/" + product.getId() + "/stock").session(session).with(csrf())
                .param("reason", "AUDIT").param("delta", "-8")).andExpect(status().isConflict());
        mvc.perform(post("/admin/shop/products/" + product.getId() + "/stock").session(session).with(csrf())
                .param("reason", "RESTOCK").param("delta", "-1")).andExpect(status().isBadRequest());
        mvc.perform(post("/admin/shop/products/" + product.getId() + "/stock").session(session).with(csrf())
                .param("reason", "RESTOCK").param("delta", "100001")).andExpect(status().isBadRequest());
        assertEquals(7, stock());
        assertEquals(List.of("ADMIN_DAMAGE", "ORDER_" + order.getId()),
                db.queryForList("SELECT reason FROM shop_stock_history WHERE product_id=? ORDER BY reason", String.class, product.getId()));
        assertEquals(-2, db.queryForObject("SELECT change_qty FROM shop_stock_history WHERE reason=?", Integer.class, "ORDER_" + order.getId()));
        mvc.perform(post("/admin/shop/products/" + product.getId() + "/active").session(session).with(csrf()).param("active", "false"))
                .andExpect(status().is3xxRedirection());
        assertFalse(db.queryForObject("SELECT active FROM shop_products WHERE id=?", Boolean.class, product.getId()));
        assertEquals(2, logs());
    }

    @Test void fulfillmentMovesOneStepAtATimeWithTrackingAndAudit() throws Exception {
        var view = page(orderPath());
        mvc.perform(post(orderPath() + "/status").session(session).param("_csrf", token(view)).param("expected", "PAID"))
                .andExpect(status().is3xxRedirection());
        assertEquals(ShopOrder.Status.PACKING, reloadOrder().getStatus());
        assertEquals(409, advance("PAID").getResponse().getStatus());           // stale expected state
        assertEquals(409, advance("SHIPPED").getResponse().getStatus());        // skipping ahead
        assertEquals(400, advance("PACKING").getResponse().getStatus());        // tracking required
        assertEquals(400, advance("PACKING", "Synthetic courier", "bad tracking!").getResponse().getStatus());
        assertEquals(302, advance("PACKING", "Synthetic courier", "SYN-1234567").getResponse().getStatus());
        var shipped = reloadOrder();
        assertEquals(ShopOrder.Status.SHIPPED, shipped.getStatus());
        assertEquals("SYN-1234567", shipped.getTrackingNumber());
        assertNotNull(shipped.getShippedAt());
        assertEquals(302, advance("SHIPPED").getResponse().getStatus());
        assertNotNull(reloadOrder().getDeliveredAt());
        assertEquals(409, advance("DELIVERED").getResponse().getStatus());      // no step after delivery, no going back
        assertEquals(ShopOrder.Status.DELIVERED, reloadOrder().getStatus());
        assertEquals(3, logs());
        mvc.perform(get("/admin/action-logs").session(session)).andExpect(content().string(containsString("SYN-1234567")));
    }

    @Test void activeCancellationOrUnsettledPaymentBlocksPacking() throws Exception {
        tx().executeWithoutResult(s -> em.persist(ShopPaymentCancellation.builder().order(em.find(ShopOrder.class, order.getId()))
                .requesterType(ShopPaymentCancellation.Requester.CUSTOMER).requestedBy(em.find(Users.class, buyer.getId()))
                .reason("Synthetic").amount(200L).paymentKey("synthetic-key").status(ShopPaymentCancellation.Status.REVIEW)
                .claimToken(UUID.randomUUID().toString()).leaseUntil(java.time.LocalDateTime.now())
                .idempotencyKey(UUID.randomUUID().toString()).attempts(1).build()));
        mvc.perform(get(orderPath()).session(session)).andExpect(content().string(containsString("취소가 진행 중이거나")));
        assertEquals(409, advance("PAID").getResponse().getStatus());
        db.update("DELETE FROM shop_payment_cancellations WHERE order_id=?", order.getId());
        db.update("UPDATE shop_payment_logs SET status='APPROVAL_REVIEW' WHERE order_id=?", order.getId());
        assertEquals(409, advance("PAID").getResponse().getStatus());
        assertEquals(ShopOrder.Status.PAID, reloadOrder().getStatus());
        assertEquals(0, logs());
    }

    private long commandCount() {return db.queryForObject("SELECT count(*) FROM admin_commands WHERE target_id=?", Long.class, order.getId());}
    private MvcResult refund(String key, String reason) throws Exception {
        return mvc.perform(post(orderPath() + "/refund").session(session).with(csrf()).param("requestKey", key).param("reason", reason)).andReturn();
    }

    @Test void refundRequestQueuesOneCommandWithAuditAndRejectsRepeats() throws Exception {
        var view = page(orderPath());
        assertTrue(view.getResponse().getContentAsString().contains("환불 요청"));
        mvc.perform(post(orderPath() + "/refund").session(session).param("requestKey", "refund-key-0001").param("reason", "x"))
                .andExpect(status().isForbidden());                                       // CSRF
        assertEquals(0, commandCount());
        assertEquals(400, refund("short", "Synthetic reason").getResponse().getStatus()); // malformed key
        assertEquals(400, refund("refund-key-0001", " ").getResponse().getStatus());      // reason required
        assertEquals(302, refund("refund-key-0001", "Synthetic reason").getResponse().getStatus());
        assertEquals(302, refund("refund-key-0001", "Synthetic reason").getResponse().getStatus()); // double click
        assertEquals(1, commandCount());
        assertEquals(1, logs());
        assertEquals(409, refund("refund-key-0002", "Synthetic reason").getResponse().getStatus()); // already waiting
        assertEquals("QUEUED", db.queryForObject("SELECT status FROM admin_commands WHERE target_id=?", String.class, order.getId()));
        assertEquals("{\"reason\":\"Synthetic reason\"}", db.queryForObject("SELECT payload FROM admin_commands WHERE target_id=?", String.class, order.getId()));
        mvc.perform(get("/admin/commands").session(session)).andExpect(status().isOk()).andExpect(content().string(containsString("ORDER_REFUND")));
        mvc.perform(get(orderPath()).session(session)).andExpect(content().string(containsString("QUEUED")));
        assertEquals(ShopOrder.Status.PAID, reloadOrder().getStatus());
    }

    @Test void refundIsRefusedForShippedOrdersAndExistingCancellations() throws Exception {
        db.update("UPDATE shop_orders SET status='SHIPPED' WHERE id=?", order.getId());
        assertEquals(409, refund("refund-key-0003", "Synthetic reason").getResponse().getStatus());
        db.update("UPDATE shop_orders SET status='PAID' WHERE id=?", order.getId());
        tx().executeWithoutResult(s -> em.persist(ShopPaymentCancellation.builder().order(em.find(ShopOrder.class, order.getId()))
                .requesterType(ShopPaymentCancellation.Requester.CUSTOMER).requestedBy(em.find(Users.class, buyer.getId()))
                .reason("Synthetic").amount(200L).paymentKey("synthetic-key").status(ShopPaymentCancellation.Status.REVIEW)
                .claimToken(UUID.randomUUID().toString()).leaseUntil(java.time.LocalDateTime.now())
                .idempotencyKey(UUID.randomUUID().toString()).attempts(1).build()));
        assertEquals(409, refund("refund-key-0004", "Synthetic reason").getResponse().getStatus());
        assertEquals(0, commandCount());
        // A REVIEW cancellation is reconciled, not refunded again; a FAILED one may be refunded again.
        mvc.perform(post(orderPath() + "/reconcile").session(session).with(csrf()).param("kind", "CANCELLATION").param("requestKey", "reconcile-key-0001"))
                .andExpect(status().is3xxRedirection());
        assertEquals("CANCELLATION_RECONCILE", db.queryForObject("SELECT type FROM admin_commands WHERE target_id=?", String.class, order.getId()));
        mvc.perform(post(orderPath() + "/reconcile").session(session).with(csrf()).param("kind", "BOGUS").param("requestKey", "reconcile-key-0002"))
                .andExpect(status().isBadRequest());
        db.update("DELETE FROM admin_commands WHERE target_id=?", order.getId());
        db.update("UPDATE shop_payment_cancellations SET status='FAILED' WHERE order_id=?", order.getId());
        assertEquals(302, refund("refund-key-0005", "Synthetic retry").getResponse().getStatus());
        assertEquals(1, commandCount());
    }

    @Test void paymentIssuesListsUnsettledApprovalsAndReconcileCreatesCommand() throws Exception {
        db.update("UPDATE shop_orders SET status='CREATED' WHERE id=?", order.getId());
        mvc.perform(get("/admin/shop/payment-issues").session(session)).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("/admin/shop/orders/" + order.getId() + "\""))));
        assertEquals(409, mvc.perform(post(orderPath() + "/reconcile").session(session).with(csrf()).param("kind", "PAYMENT").param("requestKey", "reconcile-key-0003"))
                .andReturn().getResponse().getStatus());                                  // PAID log: nothing to reconcile
        db.update("UPDATE shop_payment_logs SET status='APPROVAL_REVIEW' WHERE order_id=?", order.getId());
        mvc.perform(get("/admin/shop/payment-issues").session(session)).andExpect(content().string(containsString("/admin/shop/orders/" + order.getId() + "\"")));
        mvc.perform(get(orderPath()).session(session)).andExpect(content().string(containsString("조회 후 반영")));
        assertEquals(302, mvc.perform(post(orderPath() + "/reconcile").session(session).with(csrf()).param("kind", "PAYMENT").param("requestKey", "reconcile-key-0004"))
                .andReturn().getResponse().getStatus());
        assertEquals("PAYMENT_RECONCILE", db.queryForObject("SELECT type FROM admin_commands WHERE target_id=?", String.class, order.getId()));
        assertEquals(1, logs());
    }

    @Test void concurrentStatusChangesApplyOnce() throws Exception {
        var executor = Executors.newFixedThreadPool(2);
        try {
            var start = new CountDownLatch(1);
            Callable<Integer> call = () -> {start.await(10, TimeUnit.SECONDS); return advance("PAID").getResponse().getStatus();};
            var first = executor.submit(call);
            var second = executor.submit(call);
            start.countDown();
            var results = new ArrayList<>(List.of(first.get(30, TimeUnit.SECONDS), second.get(30, TimeUnit.SECONDS)));
            Collections.sort(results);
            assertEquals(List.of(302, 409), results);
        } finally {
            executor.shutdownNow();
            assertTrue(executor.awaitTermination(10, TimeUnit.SECONDS));
        }
        assertEquals(ShopOrder.Status.PACKING, reloadOrder().getStatus());
        assertEquals(1, logs());
    }
}
