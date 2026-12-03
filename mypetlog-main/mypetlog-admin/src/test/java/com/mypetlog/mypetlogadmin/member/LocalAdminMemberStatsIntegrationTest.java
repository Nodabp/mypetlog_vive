package com.mypetlog.mypetlogadmin.member;

import com.mypetlog.entity.embed.Money;
import com.mypetlog.entity.shop.*;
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
import java.time.LocalDate;
import java.util.UUID;
import java.util.regex.Pattern;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Admin member management and MyBatis statistics against the dedicated local integration DB. */
@EnabledIfEnvironmentVariable(named = "MYPETLOG_RUN_AUTH_TESTS", matches = "true")
@SpringBootTest(properties = "spring.jpa.hibernate.ddl-auto=validate")
@AutoConfigureMockMvc
class LocalAdminMemberStatsIntegrationTest {
    static {
        if (!"jdbc:mysql://127.0.0.1:13306/mypetlog_integration".equals(System.getenv("SPRING_DATASOURCE_URL")))
            throw new IllegalStateException("Admin member tests require the dedicated local DB");
    }
    @Autowired MockMvc mvc;
    @Autowired EntityManager em;
    @Autowired JdbcTemplate db;
    @Autowired PasswordEncoder encoder;
    @Autowired PlatformTransactionManager transactions;
    private Users admin, member, otherAdmin;
    private Role ownedAdminRole, ownedUserRole;
    private Vendor vendor;
    private ShopCategory category;
    private ShopProduct product;
    private ShopOrder order;
    private MockHttpSession session;
    private String suffix;

    private TransactionTemplate tx() {return new TransactionTemplate(transactions);}

    @BeforeEach void prepare() throws Exception {
        suffix = UUID.randomUUID().toString().replace("-", "");
        String password = "Synthetic-member!" + suffix;
        tx().executeWithoutResult(status -> {
            admin = Users.builder().email("admin-mgr-" + suffix + "@example.invalid").nickname("Synthetic member admin")
                    .passwordHash(encoder.encode(password)).enabled(true).locked(false).build();
            otherAdmin = Users.builder().email("admin-other-" + suffix + "@example.invalid").nickname("Synthetic other admin")
                    .passwordHash(encoder.encode(password)).enabled(true).locked(false).build();
            member = Users.builder().email("member-" + suffix + "@example.invalid").nickname("Synthetic member " + suffix)
                    .passwordHash(encoder.encode(password)).enabled(true).locked(false).build();
            em.persist(admin); em.persist(otherAdmin); em.persist(member);
            Role adminRole = role("ADMIN", true), userRole = role("USER", false);
            em.persist(UserRole.builder().users(admin).role(adminRole).build());
            em.persist(UserRole.builder().users(otherAdmin).role(adminRole).build());
            em.persist(UserRole.builder().users(member).role(userRole).build());
            em.persist(AuthToken.builder().users(member).provider("internal").accessToken("synthetic-access-" + suffix)
                    .refreshToken("synthetic-refresh-" + suffix).revoked(false).build());
            vendor = Vendor.builder().name("Synthetic member vendor " + suffix).type("SHOP").approved(true).build(); em.persist(vendor);
            category = ShopCategory.builder().name("Synthetic member category " + suffix).active(true).build(); em.persist(category);
            product = ShopProduct.builder().vendor(vendor).category(category).name("Synthetic stats product " + suffix)
                    .price(new Money(new BigDecimal("1500"), "KRW")).stock(10).active(true).build(); em.persist(product);
            order = ShopOrder.builder().users(member).status(ShopOrder.Status.PAID).usedPoint(0L).receiverName("Synthetic recipient")
                    .totalAmount(new Money(new BigDecimal("4500"), "KRW")).discountAmount(new Money(BigDecimal.ZERO, "KRW")).build();
            em.persist(order);
            em.persist(ShopOrderItem.builder().order(order).product(product).quantity(3).unitPrice(new Money(new BigDecimal("1500"), "KRW")).build());
        });
        var page = mvc.perform(get("/login")).andExpect(status().isOk()).andReturn();
        var initial = (MockHttpSession) page.getRequest().getSession(false);
        var result = mvc.perform(post("/login").session(initial).param("_csrf", token(page))
                .param("username", admin.getEmail()).param("password", password)).andExpect(redirectedUrl("/")).andReturn();
        session = (MockHttpSession) result.getRequest().getSession(false);
    }

    private Role role(String code, boolean admin) {
        var roles = em.createQuery("select r from Role r where r.code=:c", Role.class).setParameter("c", code).getResultList();
        if (!roles.isEmpty()) return roles.get(0);
        var role = Role.builder().code(code).name("Synthetic " + code).build();
        em.persist(role);
        if (admin) ownedAdminRole = role; else ownedUserRole = role;
        return role;
    }

    @AfterEach void cleanup() {
        if (session != null && !session.isInvalid()) session.invalidate();
        if (admin != null) db.update("DELETE FROM admin_action_logs WHERE performed_by=?", admin.getId());
        if (order != null) {
            db.update("DELETE FROM shop_order_items WHERE order_id=?", order.getId());
            db.update("DELETE FROM shop_orders WHERE id=?", order.getId());
        }
        if (product != null) db.update("DELETE FROM shop_products WHERE id=?", product.getId());
        if (category != null) db.update("DELETE FROM shop_categories WHERE id=?", category.getId());
        if (vendor != null) db.update("DELETE FROM vendor WHERE id=?", vendor.getId());
        for (Users u : new Users[]{admin, otherAdmin, member}) {
            if (u == null) continue;
            db.update("DELETE FROM auth_tokens WHERE user_id=?", u.getId());
            db.update("DELETE FROM user_roles WHERE user_id=?", u.getId());
            db.update("DELETE FROM users WHERE id=?", u.getId());
        }
        if (ownedAdminRole != null) db.update("DELETE FROM roles WHERE id=?", ownedAdminRole.getId());
        if (ownedUserRole != null) db.update("DELETE FROM roles WHERE id=?", ownedUserRole.getId());
    }

    private static String token(MvcResult page) throws Exception {
        var matcher = Pattern.compile("<input[^>]*name=\"_csrf\"[^>]*value=\"([^\"]+)\"").matcher(page.getResponse().getContentAsString());
        assertTrue(matcher.find(), "Rendered page must contain a CSRF token");
        return matcher.group(1);
    }
    private String path(Users u) {return "/admin/member/" + u.getId();}
    private MvcResult change(Users u, String action, String expected, String reason) throws Exception {
        var request = post(path(u) + "/status").session(session).with(csrf()).param("action", action).param("expected", expected);
        if (reason != null) request = request.param("reason", reason);
        return mvc.perform(request).andReturn();
    }
    private boolean flag(String column, Users u) {return db.queryForObject("SELECT " + column + " FROM users WHERE id=?", Boolean.class, u.getId());}
    private boolean revoked() {return db.queryForObject("SELECT revoked FROM auth_tokens WHERE user_id=?", Boolean.class, member.getId());}
    private long logs() {return db.queryForObject("SELECT count(*) FROM admin_action_logs WHERE performed_by=? AND target_table='users'", Long.class, admin.getId());}

    @Test void anonymousAndMissingCsrfAreRejected() throws Exception {
        mvc.perform(get("/admin/member/list")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/admin/stats")).andExpect(status().is3xxRedirection());
        mvc.perform(post(path(member) + "/status").session(session).param("action", "LOCK").param("expected", "ACTIVE").param("reason", "x"))
                .andExpect(status().isForbidden());
        assertFalse(flag("locked", member));
        assertEquals(0, logs());
    }

    @Test void listSearchAndDetailRender() throws Exception {
        mvc.perform(get("/admin/member/list").session(session).param("keyword", "MEMBER-" + suffix.substring(0, 12)))
                .andExpect(status().isOk()).andExpect(content().string(containsString(member.getEmail())))
                .andExpect(content().string(not(containsString(admin.getEmail()))));
        mvc.perform(get("/admin/member/list").session(session).param("keyword", suffix).param("state", "LOCKED"))
                .andExpect(status().isOk()).andExpect(content().string(containsString("조건에 맞는 회원이 없습니다")));
        mvc.perform(get("/admin/member/list").session(session).param("keyword", "%")).andExpect(status().isOk());
        mvc.perform(get(path(member)).session(session)).andExpect(status().isOk())
                .andExpect(content().string(containsString(member.getNickname())))
                .andExpect(content().string(containsString("유효한 API 토큰")));
        mvc.perform(get("/admin/member/999999999").session(session)).andExpect(status().isNotFound());
        mvc.perform(get("/admin/member/list").session(session).param("state", "NOPE")).andExpect(status().isBadRequest());
    }

    @Test void lockRevokesTokensAndIsAudited() throws Exception {
        var locked = change(member, "LOCK", "ACTIVE", "Synthetic abuse report");
        assertEquals(302, locked.getResponse().getStatus());
        assertTrue(flag("locked", member));
        assertTrue(revoked(), "Locking must revoke API tokens so existing sessions end");
        assertEquals(1, logs());

        // Stale screen: the account is no longer ACTIVE, so a repeated lock is refused instead of re-applied.
        assertEquals(409, change(member, "LOCK", "ACTIVE", "again").getResponse().getStatus());
        assertEquals(409, change(member, "ENABLE", "LOCKED", "not disabled").getResponse().getStatus());

        assertEquals(302, change(member, "UNLOCK", "LOCKED", "Synthetic appeal accepted").getResponse().getStatus());
        assertFalse(flag("locked", member));
        assertTrue(revoked(), "Unlocking does not revive revoked tokens; the member signs in again");

        assertEquals(302, change(member, "DISABLE", "ACTIVE", "Synthetic withdrawal request").getResponse().getStatus());
        assertFalse(flag("enabled", member));
        assertEquals(302, change(member, "ENABLE", "DISABLED", "Synthetic reactivation").getResponse().getStatus());
        assertTrue(flag("enabled", member));
        assertEquals(4, logs());
        mvc.perform(get(path(member)).session(session)).andExpect(content().string(containsString("Synthetic abuse report")));
    }

    @Test void reasonIsRequiredAndAdministratorsAreProtected() throws Exception {
        assertEquals(400, change(member, "LOCK", "ACTIVE", null).getResponse().getStatus());
        assertEquals(400, change(member, "LOCK", "ACTIVE", "   ").getResponse().getStatus());
        assertEquals(400, change(member, "LOCK", "ACTIVE", "x".repeat(201)).getResponse().getStatus());
        assertEquals(403, change(admin, "LOCK", "ACTIVE", "self").getResponse().getStatus());
        assertEquals(403, change(otherAdmin, "DISABLE", "ACTIVE", "other admin").getResponse().getStatus());
        assertFalse(flag("locked", member));
        assertFalse(flag("locked", admin));
        assertTrue(flag("enabled", otherAdmin));
        assertFalse(revoked());
        assertEquals(0, logs());
    }

    @Test void statsAggregatePaidOrdersAndValidatePeriod() throws Exception {
        String today = LocalDate.now().toString();
        mvc.perform(get("/admin/stats").session(session).param("from", today).param("to", today))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(product.getName())))
                .andExpect(content().string(containsString("4,500원")));
        mvc.perform(get("/admin/stats").session(session)).andExpect(status().isOk()).andExpect(content().string(containsString("(30일)")));
        mvc.perform(get("/admin/stats").session(session).param("from", "2026-02-01").param("to", "2026-01-01"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/admin/stats").session(session).param("from", "2024-01-01").param("to", "2026-01-01"))
                .andExpect(status().isBadRequest());

        // Canceled orders leave sales.
        db.update("UPDATE shop_orders SET status='CANCELED' WHERE id=?", order.getId());
        mvc.perform(get("/admin/stats").session(session).param("from", today).param("to", today))
                .andExpect(status().isOk()).andExpect(content().string(not(containsString(product.getName()))));
    }
}
