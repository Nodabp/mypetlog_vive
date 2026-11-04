package com.mypetlog.mypetlogapi.shop;

import com.mypetlog.common.core.error.*;
import com.mypetlog.entity.embed.Money;
import com.mypetlog.entity.shop.*;
import com.mypetlog.entity.shop.point.ShopPoint;
import com.mypetlog.entity.support.Vendor;
import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogapi.shop.service.*;
import jakarta.persistence.EntityManager;
import net.minidev.json.JSONObject;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.*;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.*;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@EnabledIfEnvironmentVariable(named="MYPETLOG_RUN_AUTH_TESTS",matches="true")
@SpringBootTest(properties="spring.jpa.hibernate.ddl-auto=validate")
@AutoConfigureMockMvc(print=MockMvcPrint.NONE)
class LocalShopApprovalIntegrationTest {
    static {if(!"jdbc:mysql://127.0.0.1:13306/mypetlog_integration".equals(System.getenv("SPRING_DATASOURCE_URL")))throw new IllegalStateException("Dedicated local DB required");}
    @Autowired EntityManager em;
    @Autowired PlatformTransactionManager transactionManager;
    @Autowired TossConfirmService service;
    @Autowired MockMvc mvc;
    @MockitoBean PaymentConfirmationGateway gateway;
    @MockitoSpyBean ShopPointService points;
    Long userId,productId,categoryId,vendorId,orderId,pointId;
    String email;
    TransactionTemplate tx;
    final String key="synthetic-approval-key";
    final List<Long> additionalOrders=new ArrayList<>();
    String providerId(){return "mypetlog1234567890_"+orderId;}
    JSONObject receipt(){var body=new JSONObject();body.put("paymentKey",key);body.put("orderId",providerId());body.put("totalAmount",150);body.put("currency","KRW");body.put("status","DONE");body.put("privateProviderField","not-for-storage");return body;}
    PaymentConfirmationGateway.Result confirm(){return service.confirmPayment(key,providerId(),150);}

    @BeforeEach void fixture() throws Exception {
        tx=new TransactionTemplate(transactionManager);email="approval-"+UUID.randomUUID()+"@example.invalid";
        tx.executeWithoutResult(status->{
            var user=Users.builder().email(email).nickname("Synthetic approval").enabled(true).locked(false).build();em.persist(user);userId=user.getId();
            var vendor=Vendor.builder().name("Synthetic "+email).type("SHOP").approved(true).build();em.persist(vendor);vendorId=vendor.getId();
            var category=ShopCategory.builder().name("Synthetic "+email).active(true).build();em.persist(category);categoryId=category.getId();
            var product=ShopProduct.builder().vendor(vendor).category(category).name("Synthetic "+email)
                    .price(new Money(new BigDecimal("100"),"KRW")).stock(100).active(true).build();em.persist(product);productId=product.getId();
            var point=ShopPoint.builder().user(user).balance(0L).build();em.persist(point);pointId=point.getId();
            var order=ShopOrder.builder().users(user).status(ShopOrder.Status.CREATED).usedPoint(0L)
                    .totalAmount(new Money(new BigDecimal("150"),"KRW"))
                    .discountAmount(new Money(new BigDecimal("50"),"KRW")).build();em.persist(order);orderId=order.getId();
            em.persist(ShopOrderItem.builder().order(order).product(product).quantity(2).unitPrice(new Money(new BigDecimal("100"),"KRW")).build());
        });
        when(gateway.confirm(any())).thenAnswer(call->new PaymentConfirmationGateway.Result(200,receipt()));
    }

    @AfterEach void cleanup() {
        // Only this test's committed synthetic IDs are removed; existing data is untouched.
        if(tx==null || userId==null)return;
        tx.executeWithoutResult(status->{
            var ids=new ArrayList<>(additionalOrders);ids.add(orderId);
            for(String entity:List.of("ShopPaymentLog","ShopOrderItem"))
                em.createQuery("delete from "+entity+" e where e.order.id in :ids").setParameter("ids",ids).executeUpdate();
            em.createQuery("delete from ShopStockHistory h where h.product.id=:id").setParameter("id",productId).executeUpdate();
            em.createQuery("delete from ShopPointHistory h where h.user.id=:id").setParameter("id",userId).executeUpdate();
            em.createQuery("delete from ShopPoint p where p.user.id=:id").setParameter("id",userId).executeUpdate();
            for(Long id:additionalOrders){var extra=em.find(ShopOrder.class,id);if(extra!=null)em.remove(extra);}em.flush();
            for(var pair:List.of(new Object[]{ShopOrder.class,orderId},new Object[]{ShopProduct.class,productId},new Object[]{ShopCategory.class,categoryId},new Object[]{Vendor.class,vendorId},new Object[]{Users.class,userId})){
                var entity=em.find((Class<?>)pair[0],pair[1]);if(entity!=null)em.remove(entity);
            }
            em.flush();
        });
    }
    void assertSettled(int stock,long balance,long logs){tx.executeWithoutResult(status->{assertEquals(stock,em.find(ShopProduct.class,productId).getStock());assertEquals(balance,em.find(ShopPoint.class,pointId).getBalance());assertEquals(logs,count("ShopPaymentLog"));assertEquals(logs,count("ShopPointHistory"));assertEquals(logs,em.createQuery("select count(h) from ShopStockHistory h where h.product.id=:id",Long.class).setParameter("id",productId).getSingleResult());});}
    long count(String entity){return em.createQuery("select count(e) from "+entity+" e where e.order.id=:id",Long.class).setParameter("id",orderId).getSingleResult();}
    void assertCreated(){assertEquals(ShopOrder.Status.CREATED,tx.execute(status->em.find(ShopOrder.class,orderId).getStatus()));}

    @Test void finalDiscountedAmountAndRepeatedHttpApprovalSettleOnce() throws Exception {
        mvc.perform(get("/api/payment/"+orderId+"/amount").with(user(email).roles("USER")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalAmount").value(150));
        String body="{\"paymentKey\":\""+key+"\",\"orderId\":\""+providerId()+"\",\"amount\":\"150\",\"orderStatus\":\"payReceive\"}";
        for(int i=0;i<2;i++)mvc.perform(post("/api/payment/confirm").with(user(email).roles("USER")).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andExpect(jsonPath("$.processed").value(true));
        assertSettled(98,7,1);verify(gateway,times(1)).confirm(any());
        tx.executeWithoutResult(status->{var log=em.createQuery("select p from ShopPaymentLog p where p.order.id=:id",ShopPaymentLog.class).setParameter("id",orderId).getSingleResult();assertFalse(log.getRawPayload().contains("privateProviderField"));assertTrue(log.getRawPayload().length()<=400);});
    }
    @Test void stockShortageStopsBeforeProvider(){tx.executeWithoutResult(status->em.find(ShopProduct.class,productId).setStock(1));assertThrows(CustomException.class,this::confirm);assertSettled(1,0,0);assertCreated();verifyNoInteractions(gateway);}
    @Test void rejectedProviderDoesNotSettle() throws Exception {when(gateway.confirm(any())).thenReturn(new PaymentConfirmationGateway.Result(400,new JSONObject()));assertEquals(400,confirm().status());assertSettled(100,0,0);assertCreated();}
    @Test void mismatchedReceiptDoesNotSettle() throws Exception {var body=receipt();body.put("totalAmount",200);when(gateway.confirm(any())).thenReturn(new PaymentConfirmationGateway.Result(200,body));assertEquals(ErrorCode.PAYMENT_REVIEW_REQUIRED,assertThrows(CustomException.class,this::confirm).getErrorCode());assertSettled(100,0,0);assertCreated();}
    @Test void localFailureRollsBackAndSameReceiptCanRecoverOnce() throws Exception {
        doAnswer(call->{call.callRealMethod();throw new IllegalStateException("synthetic-local-failure");})
                .when(points).earnPoint(eq(userId),eq(7L),anyString(),any());
        assertThrows(IllegalStateException.class,this::confirm);assertSettled(100,0,0);assertCreated();
        reset(points);assertEquals(200,confirm().status());assertEquals(200,confirm().status());assertSettled(98,7,1);verify(gateway,times(2)).confirm(any());
    }
    @Test void concurrentSameOrderApprovalsOnlyContactProviderOnce() throws Exception {
        var entered=new CountDownLatch(1);var release=new CountDownLatch(1);
        when(gateway.confirm(any())).thenAnswer(call->{entered.countDown();if(!release.await(10,TimeUnit.SECONDS))throw new IllegalStateException("Synthetic gateway wait timed out");return new PaymentConfirmationGateway.Result(200,receipt());});
        var executor=Executors.newFixedThreadPool(2);
        try {var first=executor.submit(this::confirm);assertTrue(entered.await(10,TimeUnit.SECONDS));var second=executor.submit(this::confirm);release.countDown();assertEquals(200,first.get(20,TimeUnit.SECONDS).status());assertEquals(200,second.get(20,TimeUnit.SECONDS).status());}
        finally {release.countDown();executor.shutdownNow();assertTrue(executor.awaitTermination(10,TimeUnit.SECONDS));}
        assertSettled(98,7,1);verify(gateway,times(1)).confirm(any());
    }
    @Test void differentKeyCannotReplayPaidOrder() throws Exception {confirm();assertThrows(CustomException.class,()->service.confirmPayment("other-key",providerId(),150));assertSettled(98,7,1);verify(gateway,times(1)).confirm(any());}
    @Test void canceledOrderNeverReachesProvider(){tx.executeWithoutResult(status->em.find(ShopOrder.class,orderId).setStatus(ShopOrder.Status.CANCELED));assertThrows(CustomException.class,this::confirm);assertSettled(100,0,0);verifyNoInteractions(gateway);}

    @Test void missingPointAccountIsPreparedBeforeProvider() throws Exception {
        tx.executeWithoutResult(status->em.remove(em.find(ShopPoint.class,pointId)));
        when(gateway.confirm(any())).thenAnswer(call->{assertEquals(0L,em.createQuery("select p.balance from ShopPoint p where p.user.id=:id",Long.class).setParameter("id",userId).getSingleResult());return new PaymentConfirmationGateway.Result(200,receipt());});
        assertEquals(200,confirm().status());
        pointId=tx.execute(status->em.createQuery("select p.id from ShopPoint p where p.user.id=:id",Long.class).setParameter("id",userId).getSingleResult());
        assertSettled(98,7,1);
    }
    @Test void rewardOverflowIsRejectedBeforeProvider() {
        tx.executeWithoutResult(status->em.find(ShopPoint.class,pointId).setBalance(Long.MAX_VALUE));
        assertEquals(ErrorCode.PAYMENT_REVIEW_REQUIRED,assertThrows(CustomException.class,this::confirm).getErrorCode());
        assertSettled(100,Long.MAX_VALUE,0);assertCreated();verifyNoInteractions(gateway);
    }

    @Test void competingOrdersCannotOversellSharedStock() throws Exception {
        Long second=tx.execute(status->{
            var product=em.find(ShopProduct.class,productId);product.setStock(3);
            var order=ShopOrder.builder().users(em.find(Users.class,userId)).status(ShopOrder.Status.CREATED).usedPoint(0L)
                    .totalAmount(new Money(new BigDecimal("150"),"KRW")).discountAmount(new Money(BigDecimal.ZERO,"KRW")).build();em.persist(order);
            em.persist(ShopOrderItem.builder().order(order).product(product).quantity(2).unitPrice(new Money(new BigDecimal("100"),"KRW")).build());return order.getId();
        });additionalOrders.add(second);
        var entered=new CountDownLatch(1);var release=new CountDownLatch(1);
        when(gateway.confirm(any())).thenAnswer(call->{entered.countDown();if(!release.await(10,TimeUnit.SECONDS))throw new IllegalStateException("Synthetic wait timed out");return new PaymentConfirmationGateway.Result(200,receipt());});
        var executor=Executors.newFixedThreadPool(2);
        try {var first=executor.submit(this::confirm);assertTrue(entered.await(10,TimeUnit.SECONDS));var other=executor.submit(()->service.confirmPayment("second-key","mypetlog1234567890_"+second,150));release.countDown();assertEquals(200,first.get(20,TimeUnit.SECONDS).status());var error=assertThrows(ExecutionException.class,()->other.get(20,TimeUnit.SECONDS));assertInstanceOf(CustomException.class,error.getCause());}
        finally{release.countDown();executor.shutdownNow();assertTrue(executor.awaitTermination(10,TimeUnit.SECONDS));}
        assertSettled(1,7,1);verify(gateway,times(1)).confirm(any());
    }
}
