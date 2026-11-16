package com.mypetlog.mypetlogapi.shop;

import com.mypetlog.entity.embed.Money;
import com.mypetlog.entity.shop.*;
import com.mypetlog.entity.shop.coupon.*;
import com.mypetlog.entity.shop.discount.ShopDiscountPolicy;
import com.mypetlog.entity.shop.mapped.ShopDiscountPolicyProduct;
import com.mypetlog.entity.shop.point.ShopPoint;
import com.mypetlog.entity.support.Vendor;
import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogapi.shop.service.PaymentConfirmationGateway;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.*;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

@EnabledIfEnvironmentVariable(named="MYPETLOG_RUN_AUTH_TESTS",matches="true")
@SpringBootTest(properties="spring.jpa.hibernate.ddl-auto=validate")
@AutoConfigureMockMvc(print=MockMvcPrint.NONE)
class LocalShopCouponIntegrationTest {
    static {if(!"jdbc:mysql://127.0.0.1:13306/mypetlog_integration".equals(System.getenv("SPRING_DATASOURCE_URL")))throw new IllegalStateException("Dedicated DB required");}
    @Autowired EntityManager em;
    @Autowired JdbcTemplate db;
    @Autowired MockMvc mvc;
    @Autowired PlatformTransactionManager manager;
    @MockitoBean PaymentConfirmationGateway gateway;
    @MockitoBean org.springframework.web.reactive.function.client.WebClient.Builder webClientBuilder;
    Long actor,other,issueId,couponId,productId,categoryId,vendorId,policyId;
    String email;
    TransactionTemplate tx;
    @BeforeEach void fixture() {
        clearInvocations(gateway,webClientBuilder);
        tx=new TransactionTemplate(manager);email="coupon-"+UUID.randomUUID()+"@example.invalid";
        tx.executeWithoutResult(status->{
            var a=Users.builder().email(email).nickname("Synthetic coupon").enabled(true).locked(false).build();em.persist(a);actor=a.getId();
            var b=Users.builder().email("other-"+email).nickname("Synthetic other").enabled(true).locked(false).build();em.persist(b);other=b.getId();
            var vendor=Vendor.builder().name(email).type("SHOP").approved(true).build();em.persist(vendor);vendorId=vendor.getId();
            var category=ShopCategory.builder().name(email).active(true).build();em.persist(category);categoryId=category.getId();
            var product=ShopProduct.builder().name(email).category(category).vendor(vendor).price(new Money(new BigDecimal("10000"),"KRW")).stock(100).active(true).build();em.persist(product);productId=product.getId();
            em.persist(ShopCartItem.builder().users(a).product(product).quantity(2).build());
            em.persist(ShopPoint.builder().user(a).balance(5000L).build());
            var coupon=ShopCoupon.builder().code("IT_"+UUID.randomUUID()).name("Synthetic coupon").active(true).discountType(ShopCoupon.DiscountType.FIXED)
                    .discountValue(new Money(new BigDecimal("100"),"KRW")).minOrderAmount(1000L).validFrom(LocalDateTime.now().minusDays(1)).validTo(LocalDateTime.now().plusDays(1)).build();em.persist(coupon);couponId=coupon.getId();
            var issue=ShopCouponIssue.builder().coupon(coupon).user(a).used(false).build();em.persist(issue);issueId=issue.getId();
        });
    }
    @AfterEach void cleanup() {
        if(actor==null)return;
        tx.executeWithoutResult(status->{
            db.update("DELETE FROM shop_order_discount WHERE order_id IN (SELECT id FROM shop_orders WHERE user_id=?)",actor);
            db.update("DELETE FROM shop_point_history WHERE user_id=?",actor);
            db.update("DELETE FROM shop_order_item_options WHERE order_item_id IN (SELECT i.id FROM shop_order_items i JOIN shop_orders o ON i.order_id=o.id WHERE o.user_id=?)",actor);
            db.update("DELETE FROM shop_order_items WHERE order_id IN (SELECT id FROM shop_orders WHERE user_id=?)",actor);
            db.update("UPDATE shop_orders SET coupon_issue_id=NULL WHERE user_id=?",actor);
            if(issueId!=null)db.update("DELETE FROM shop_coupon_issues WHERE id=?",issueId);
            db.update("DELETE FROM shop_orders WHERE user_id=?",actor);
            db.update("DELETE FROM shop_cart_items WHERE user_id=?",actor);
            db.update("DELETE FROM shop_points WHERE user_id=?",actor);
            if(policyId!=null){db.update("DELETE FROM shop_discount_policy_products WHERE policy_id=?",policyId);db.update("DELETE FROM shop_discount_policies WHERE id=?",policyId);}
            if(couponId!=null)db.update("DELETE FROM shop_coupons WHERE id=?",couponId);
            if(productId!=null)db.update("DELETE FROM shop_products WHERE id=?",productId);
            if(categoryId!=null)db.update("DELETE FROM shop_categories WHERE id=?",categoryId);
            if(vendorId!=null)db.update("DELETE FROM vendor WHERE id=?",vendorId);
            db.update("DELETE FROM users WHERE id IN (?,?)",actor,other);
        });
    }
    String body(long points){return "{\"receiverName\":\"Synthetic\",\"receiverPhone\":\"010-0000-0000\",\"currency\":\"KRW\",\"usedPoints\":"+points+",\"couponId\":"+issueId+"}";}
    org.springframework.test.web.servlet.MvcResult create(long points)throws Exception{return mvc.perform(post("/api/order/items/create").param("userId",actor.toString()).with(user(email).roles("USER")).contentType(MediaType.APPLICATION_JSON).content(body(points))).andReturn();}
    void unchanged(){assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM shop_orders WHERE user_id=?",Integer.class,actor));assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM shop_cart_items WHERE user_id=?",Integer.class,actor));assertEquals(5000L,db.queryForObject("SELECT balance FROM shop_points WHERE user_id=?",Long.class,actor));verifyNoInteractions(gateway,webClientBuilder);}
    void productDiscount(){tx.executeWithoutResult(s->{var policy=ShopDiscountPolicy.builder().name(email).active(true).reusable(false).priority(1).discountType(ShopDiscountPolicy.DiscountType.PERCENT).discountValue(new Money(new BigDecimal("10"),"KRW")).startAt(LocalDateTime.now().minusDays(1)).endAt(LocalDateTime.now().plusDays(1)).build();em.persist(policy);policyId=policy.getId();em.persist(ShopDiscountPolicyProduct.builder().id(new ShopDiscountPolicyProduct.Id(policyId,productId)).build());});}

    @Test void foreignCouponCannotCreateOrder()throws Exception{db.update("UPDATE shop_coupon_issues SET user_id=? WHERE id=?",other,issueId);assertEquals(403,create(1000).getResponse().getStatus());unchanged();}
    @ParameterizedTest @ValueSource(strings={"used","attached","expired","future","inactive","deleted"})
    void unavailableCouponCannotCreateOrder(String kind)throws Exception{
        switch(kind){
            case "used"->db.update("UPDATE shop_coupon_issues SET used=1 WHERE id=?",issueId);
            case "attached"->{db.update("INSERT INTO shop_orders(user_id,status,used_point,created_at,updated_at) VALUES(?,'CREATED',0,NOW(6),NOW(6))",actor);Long id=db.queryForObject("SELECT id FROM shop_orders WHERE user_id=?",Long.class,actor);db.update("UPDATE shop_coupon_issues SET order_id=? WHERE id=?",id,issueId);}
            case "expired"->db.update("UPDATE shop_coupons SET valid_to=DATE_SUB(NOW(6),INTERVAL 1 DAY) WHERE id=?",couponId);
            case "future"->db.update("UPDATE shop_coupons SET valid_from=DATE_ADD(NOW(6),INTERVAL 1 DAY) WHERE id=?",couponId);
            case "inactive"->db.update("UPDATE shop_coupons SET active=0 WHERE id=?",couponId);
            case "deleted"->db.update("UPDATE shop_coupon_issues SET deleted_at=NOW(6) WHERE id=?",issueId);
        }
        int before=db.queryForObject("SELECT COUNT(*) FROM shop_orders WHERE user_id=?",Integer.class,actor);
        assertEquals(409,create(1000).getResponse().getStatus());
        assertEquals(before,db.queryForObject("SELECT COUNT(*) FROM shop_orders WHERE user_id=?",Integer.class,actor));
        assertEquals(5000L,db.queryForObject("SELECT balance FROM shop_points WHERE user_id=?",Long.class,actor));
    }
    @Test void couponMinimumUsesSubtotalAfterProductDiscount()throws Exception{productDiscount();db.update("UPDATE shop_coupons SET min_order_amount=19000 WHERE id=?",couponId);assertEquals(400,create(1000).getResponse().getStatus());unchanged();}
    @Test void productQuantityThenCouponThenPointsAgreeWithStoredTotals()throws Exception{
        productDiscount();db.update("UPDATE shop_coupons SET discount_type='PERCENT',amount=10,min_order_amount=18000 WHERE id=?",couponId);
        var result=create(1000);assertEquals(200,result.getResponse().getStatus());
        var json=new tools.jackson.databind.ObjectMapper().readTree(result.getResponse().getContentAsString());
        assertEquals(15200,json.path("totalAmount").asLong());assertEquals(4800,json.path("totalDiscount").asLong());
        assertEquals(18000,json.path("items").get(0).path("finalPrice").asLong());
        assertEquals(4000L,db.queryForObject("SELECT balance FROM shop_points WHERE user_id=?",Long.class,actor));
        verifyNoInteractions(gateway,webClientBuilder);
    }
    @ParameterizedTest @ValueSource(longs={-1000,21000})
    void invalidPointUseDoesNotConsumeCouponOrCart(long points)throws Exception{assertEquals(400,create(points).getResponse().getStatus());unchanged();}
    @Test void couponMinimumIsCheckedBeforePoints()throws Exception{
        db.update("UPDATE shop_coupons SET min_order_amount=20000 WHERE id=?",couponId);
        assertEquals(200,create(5000).getResponse().getStatus());
        assertEquals(new BigDecimal("14900"),db.queryForObject("SELECT amount FROM shop_orders WHERE user_id=?",BigDecimal.class,actor).stripTrailingZeros().setScale(0));
    }
    @Test void percentageCouponRoundsDownToWholeWon()throws Exception{
        db.update("UPDATE shop_coupons SET discount_type='PERCENT',amount=33.3333 WHERE id=?",couponId);
        assertEquals(200,create(1000).getResponse().getStatus());
        assertEquals(0,db.queryForObject("SELECT amount FROM shop_orders WHERE user_id=?",BigDecimal.class,actor).compareTo(new BigDecimal("12334")));
    }
    @Test void fractionalPercentageMatchesWholeWonFrontendPreview()throws Exception{
        db.update("UPDATE shop_products SET amount=1500 WHERE id=?",productId);
        db.update("UPDATE shop_coupons SET discount_type='PERCENT',amount=2.3 WHERE id=?",couponId);
        var result=create(0);assertEquals(200,result.getResponse().getStatus());
        var json=new tools.jackson.databind.ObjectMapper().readTree(result.getResponse().getContentAsString());
        assertEquals(2931,json.path("totalAmount").asLong());assertEquals(69,json.path("totalDiscount").asLong());
        verifyNoInteractions(gateway,webClientBuilder);
    }
    @Test void pointsCannotExceedAmountRemainingAfterCoupon()throws Exception{
        db.update("UPDATE shop_coupons SET amount=19500 WHERE id=?",couponId);
        assertEquals(400,create(1000).getResponse().getStatus());unchanged();
        assertEquals(0,db.queryForObject("SELECT CAST(used AS UNSIGNED) FROM shop_coupon_issues WHERE id=?",Integer.class,issueId));
    }
    @ParameterizedTest @ValueSource(strings={"negative","rate-over-100","foreign-currency","fractional-fixed"})
    void invalidCouponMoneyDoesNotChangeOrderState(String kind)throws Exception{
        switch(kind){
            case "negative"->db.update("UPDATE shop_coupons SET amount=-1 WHERE id=?",couponId);
            case "rate-over-100"->db.update("UPDATE shop_coupons SET discount_type='PERCENT',amount=101 WHERE id=?",couponId);
            case "foreign-currency"->db.update("UPDATE shop_coupons SET currency='USD' WHERE id=?",couponId);
            case "fractional-fixed"->db.update("UPDATE shop_coupons SET amount=0.5 WHERE id=?",couponId);
        }
        assertEquals(400,create(1000).getResponse().getStatus());unchanged();
    }
    @Test void couponListIsPrivate()throws Exception{
        assertEquals(401,mvc.perform(get("/api/user/coupons/available").param("userId",actor.toString())).andReturn().getResponse().getStatus());
        assertEquals(403,mvc.perform(get("/api/user/coupons/available").param("userId",other.toString()).with(user(email).roles("USER"))).andReturn().getResponse().getStatus());
        assertEquals(200,mvc.perform(get("/api/user/coupons/available").param("userId",actor.toString()).with(user(email).roles("USER"))).andReturn().getResponse().getStatus());
    }
    @Test void legacyApplyCannotReserveCouponWithoutRecalculatingOrder()throws Exception{
        db.update("INSERT INTO shop_orders(user_id,status,used_point,created_at,updated_at) VALUES(?,'CREATED',0,NOW(6),NOW(6))",actor);
        Long id=db.queryForObject("SELECT id FROM shop_orders WHERE user_id=?",Long.class,actor);
        assertEquals(409,mvc.perform(post("/api/user/coupons/"+issueId+"/apply").param("userId",actor.toString()).param("orderId",id.toString()).with(user(email).roles("USER"))).andReturn().getResponse().getStatus());
        assertEquals(0,db.queryForObject("SELECT CAST(used AS UNSIGNED) FROM shop_coupon_issues WHERE id=?",Integer.class,issueId));
    }
    @Test void simultaneousOrdersCanConsumeCouponOnlyOnce()throws Exception{
        var pool=Executors.newFixedThreadPool(2);var start=new CountDownLatch(1);
        try{
            Callable<Integer> request=()->{start.await();return create(1000).getResponse().getStatus();};
            var a=pool.submit(request);var b=pool.submit(request);start.countDown();
            var codes=new ArrayList<>(List.of(a.get(30,TimeUnit.SECONDS),b.get(30,TimeUnit.SECONDS)));Collections.sort(codes);assertEquals(List.of(200,409),codes);
            assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM shop_orders WHERE user_id=?",Integer.class,actor));assertEquals(4000L,db.queryForObject("SELECT balance FROM shop_points WHERE user_id=?",Long.class,actor));
        }finally{pool.shutdownNow();}
    }
    @Test void cancellationAndNewUseOfSameCouponLeaveOneCurrentReservation()throws Exception{
        var first=create(1000);assertEquals(200,first.getResponse().getStatus());
        long oldId=new tools.jackson.databind.ObjectMapper().readTree(first.getResponse().getContentAsString()).path("orderId").asLong();
        db.update("INSERT INTO shop_cart_items(user_id,product_id,quantity,created_at,updated_at) VALUES(?,?,2,NOW(6),NOW(6))",actor,productId);
        var pool=Executors.newFixedThreadPool(2);var start=new CountDownLatch(1);
        try{
            var cancellation=pool.submit(()->{start.await();return mvc.perform(post("/api/order/items/"+oldId+"/cancel").with(user(email).roles("USER"))).andReturn().getResponse().getStatus();});
            var creation=pool.submit(()->{start.await();return create(1000).getResponse().getStatus();});start.countDown();
            assertEquals(200,cancellation.get(30,TimeUnit.SECONDS));int created=creation.get(30,TimeUnit.SECONDS);
            assertTrue(created==200 || created==409);
            if(created==409)assertEquals(200,create(1000).getResponse().getStatus());
            assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM shop_orders WHERE user_id=? AND status='CREATED'",Integer.class,actor));
            assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM shop_orders WHERE user_id=? AND status='CANCELED'",Integer.class,actor));
            assertEquals(4000L,db.queryForObject("SELECT balance FROM shop_points WHERE user_id=?",Long.class,actor));
            assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM shop_coupon_issues i JOIN shop_orders o ON i.order_id=o.id WHERE i.id=? AND i.used=1 AND o.status='CREATED'",Integer.class,issueId));
            verifyNoInteractions(gateway,webClientBuilder);
        }finally{pool.shutdownNow();}
    }
}
