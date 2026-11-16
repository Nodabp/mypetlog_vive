package com.mypetlog.mypetlogapi.shop;

import com.mypetlog.entity.embed.Money;
import com.mypetlog.entity.shop.*;
import com.mypetlog.entity.shop.point.*;
import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogapi.shop.service.*;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.test.web.servlet.MockMvc;
import java.math.BigDecimal;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.clearInvocations;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@EnabledIfEnvironmentVariable(named="MYPETLOG_RUN_AUTH_TESTS",matches="true")
@SpringBootTest(properties="spring.jpa.hibernate.ddl-auto=validate")
@AutoConfigureMockMvc(print=MockMvcPrint.NONE)
@Transactional
class LocalShopCancellationIntegrationTest {
    static {if(!"jdbc:mysql://127.0.0.1:13306/mypetlog_integration".equals(System.getenv("SPRING_DATASOURCE_URL")))throw new IllegalStateException("Dedicated local DB required");}
    @Autowired EntityManager em;
    @Autowired MockMvc mvc;
    @Autowired ShopOrderItemService orders;
    @MockitoBean WebClient.Builder webClientBuilder;
    @MockitoBean PaymentConfirmationGateway gateway;
    private ShopOrder order;
    private ShopPoint point;
    private String email;

    @BeforeEach void fixture() {
        // Application startup builds the shared client; measure cancellation calls only.
        clearInvocations(webClientBuilder,gateway);
        email="cancel-"+UUID.randomUUID()+"@example.invalid";
        var user=Users.builder().email(email)
                .nickname("Synthetic cancellation").enabled(true).locked(false).build();em.persist(user);
        point=ShopPoint.builder().user(user).balance(80L).build();em.persist(point);
        order=ShopOrder.builder().users(user).status(ShopOrder.Status.CREATED).usedPoint(20L)
                .totalAmount(new Money(new BigDecimal("200"),"KRW"))
                .discountAmount(new Money(new BigDecimal("20"),"KRW")).build();em.persist(order);
        em.persist(ShopPointHistory.builder().user(user).order(order).type(ShopPointHistory.Type.USE)
                .amount(20L).description("Synthetic use").build());em.flush();
    }

    @Test void unpaidCancellationRestoresUsedPointsExactlyOnceInDatabase() throws Exception {
        Long id=order.getId();
        mvc.perform(post("/api/order/items/"+id+"/cancel").with(user(email).roles("USER"))).andExpect(status().isOk());em.flush();em.clear();
        assertEquals(ShopOrder.Status.CANCELED,em.find(ShopOrder.class,id).getStatus());
        assertEquals(100L,em.find(ShopPoint.class,point.getId()).getBalance());
        mvc.perform(post("/api/order/items/"+id+"/cancel").with(user(email).roles("USER"))).andExpect(status().isOk());em.flush();em.clear();
        assertEquals(100L,em.find(ShopPoint.class,point.getId()).getBalance());
        assertEquals(2L,em.createQuery("select count(h) from ShopPointHistory h where h.order.id=:id",Long.class)
                .setParameter("id",id).getSingleResult());
        verifyNoInteractions(webClientBuilder,gateway);
    }

    @Test void fulfillmentRejectionLeavesDatabaseUnchanged() throws Exception {
        order.setStatus(ShopOrder.Status.SHIPPED);em.flush();
        mvc.perform(post("/api/order/items/"+order.getId()+"/cancel").with(user(email).roles("USER"))).andExpect(status().isConflict());
        // The participating transaction is rollback-only after rejection; inspect its unchanged state.
        assertEquals(ShopOrder.Status.SHIPPED,order.getStatus());assertEquals(80L,point.getBalance());
        verifyNoInteractions(webClientBuilder,gateway);
    }

    @Test void staleManagedOrderCannotRepeatCompletedCancellation() throws Exception {
        em.createQuery("update ShopOrder o set o.status=:status where o.id=:id")
                .setParameter("status",ShopOrder.Status.CANCELED).setParameter("id",order.getId()).executeUpdate();
        assertEquals(ShopOrder.Status.CREATED,order.getStatus());
        mvc.perform(post("/api/order/items/"+order.getId()+"/cancel").with(user(email).roles("USER")))
                .andExpect(status().isOk());
        em.flush();em.clear();
        assertEquals(ShopOrder.Status.CANCELED,em.find(ShopOrder.class,order.getId()).getStatus());
        assertEquals(80L,em.find(ShopPoint.class,point.getId()).getBalance());
        assertEquals(1L,em.createQuery("select count(h) from ShopPointHistory h where h.order.id=:id",Long.class)
                .setParameter("id",order.getId()).getSingleResult());
        verifyNoInteractions(webClientBuilder,gateway);
    }

    @Test void cancellationRecoversActualHistoricalRewardsOnlyOnce() throws Exception {
        em.persist(ShopPointHistory.builder().user(order.getUsers()).order(order).type(ShopPointHistory.Type.EARN)
                .amount(30L).description("Synthetic historical rewards").build());em.flush();
        Long id=order.getId();
        mvc.perform(post("/api/order/items/"+id+"/cancel").with(user(email).roles("USER"))).andExpect(status().isOk());
        em.flush();em.clear();
        assertEquals(70L,em.find(ShopPoint.class,point.getId()).getBalance());
        mvc.perform(post("/api/order/items/"+id+"/cancel").with(user(email).roles("USER"))).andExpect(status().isOk());
        em.flush();em.clear();
        assertEquals(70L,em.find(ShopPoint.class,point.getId()).getBalance());
        assertEquals(4L,em.createQuery("select count(h) from ShopPointHistory h where h.order.id=:id",Long.class)
                .setParameter("id",id).getSingleResult());
        verifyNoInteractions(webClientBuilder,gateway);
    }

    @Test void insufficientRewardBalanceStopsPaidRefundBeforeAnyProviderCall() throws Exception {
        point.setBalance(0L);order.setStatus(ShopOrder.Status.PAID);
        em.persist(ShopPointHistory.builder().user(order.getUsers()).order(order).type(ShopPointHistory.Type.EARN)
                .amount(30L).description("Synthetic spent rewards").build());em.flush();
        mvc.perform(post("/api/order/items/"+order.getId()+"/cancel").with(user(email).roles("USER")))
                .andExpect(status().isConflict());
        assertEquals(0L,point.getBalance());assertEquals(ShopOrder.Status.PAID,order.getStatus());
        verifyNoInteractions(webClientBuilder,gateway);
    }

    @Test void optionOrderKeepsBoundedJsonAndIndependentNamePriceSnapshot() {
        var suffix=UUID.randomUUID().toString();
        var vendor=com.mypetlog.entity.support.Vendor.builder().name("Synthetic "+suffix).type("SHOP").approved(true).build();em.persist(vendor);
        var category=ShopCategory.builder().name("Synthetic "+suffix).active(true).build();em.persist(category);
        var product=ShopProduct.builder().vendor(vendor).category(category).name("Synthetic "+suffix)
                .description("Long product metadata ".repeat(30))
                .price(new Money(new BigDecimal("100"),"KRW")).stock(100).active(true).build();em.persist(product);
        var option=ShopProductOption.builder().product(product).name("\"".repeat(100))
                .priceDiff(new Money(new BigDecimal("20"),"KRW")).stock(100).active(true).build();em.persist(option);
        em.persist(ShopCartItem.builder().users(order.getUsers()).product(product).option(option).quantity(2).build());em.flush();
        var request=new com.mypetlog.mypetlogapi.shop.dto.order.CreateOrderRequest();
        request.setCurrency("KRW");request.setUsedPoints(0L);request.setReceiverName("Synthetic recipient");
        var created=orders.createOrderFromCart(order.getUsers().getId(),request);em.flush();
        var item=em.createQuery("select i from ShopOrderItem i where i.order.id=:id",ShopOrderItem.class)
                .setParameter("id",created.getOrderId()).getSingleResult();
        assertTrue(item.getOptionJsonSnapshot().length()<=200);
        assertEquals(option.getId().longValue(),new tools.jackson.databind.ObjectMapper().readTree(item.getOptionJsonSnapshot()).path("id").asLong());
        assertEquals(0,created.getTotalAmount().compareTo(new BigDecimal("240")));
        option.setName("Changed option");option.setPriceDiff(new Money(new BigDecimal("999"),"KRW"));em.flush();em.clear();
        var snapshot=em.createQuery("select o from ShopOrderItemOption o where o.orderItem.id=:id",ShopOrderItemOption.class)
                .setParameter("id",item.getId()).getSingleResult();
        assertEquals("\"".repeat(100),snapshot.getNameSnapshot());
        assertEquals(0,snapshot.getPriceSnapshot().getAmount().compareTo(new BigDecimal("20")));
        verifyNoInteractions(webClientBuilder,gateway);
    }

    @Test void creatingUnpaidOrderDoesNotEarnRewards() {
        var suffix=UUID.randomUUID().toString();
        var vendor=com.mypetlog.entity.support.Vendor.builder().name("Synthetic "+suffix).type("SHOP").approved(true).build();em.persist(vendor);
        var category=ShopCategory.builder().name("Synthetic "+suffix).active(true).build();em.persist(category);
        var product=ShopProduct.builder().vendor(vendor).category(category).name("Synthetic "+suffix)
                .price(new Money(new BigDecimal("100"),"KRW")).stock(100).active(true).build();em.persist(product);
        em.persist(ShopCartItem.builder().users(order.getUsers()).product(product).quantity(2).build());em.flush();
        var request=new com.mypetlog.mypetlogapi.shop.dto.order.CreateOrderRequest();
        request.setCurrency("KRW");request.setUsedPoints(0L);request.setReceiverName("Synthetic recipient");
        var created=orders.createOrderFromCart(order.getUsers().getId(),request);em.flush();em.clear();
        assertEquals(ShopOrder.Status.CREATED,em.find(ShopOrder.class,created.getOrderId()).getStatus());
        assertEquals(80L,em.find(ShopPoint.class,point.getId()).getBalance());
        assertEquals(0L,em.createQuery("select count(h) from ShopPointHistory h where h.order.id=:id",Long.class)
                .setParameter("id",created.getOrderId()).getSingleResult());
        verifyNoInteractions(webClientBuilder,gateway);
    }
}
