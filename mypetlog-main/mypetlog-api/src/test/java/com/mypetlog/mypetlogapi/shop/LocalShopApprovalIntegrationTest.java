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
    @Autowired ShopOrderItemService orderService;
    @Autowired MockMvc mvc;
    @MockitoBean PaymentConfirmationGateway gateway;
    @MockitoSpyBean ShopPointService points;
    @MockitoSpyBean PaymentApprovalLedger ledger;
    @MockitoBean java.time.Clock paymentClock;
    @MockitoBean org.springframework.web.reactive.function.client.WebClient.Builder webClientBuilder;
    final java.util.concurrent.atomic.AtomicLong now=new java.util.concurrent.atomic.AtomicLong(System.currentTimeMillis());
    Long userId,productId,categoryId,vendorId,orderId,pointId;
    String email;
    TransactionTemplate tx;
    final String key="synthetic-approval-key";
    final List<Long> additionalOrders=new ArrayList<>();
    String providerId(){return "mypetlog1234567890_"+orderId;}
    JSONObject receipt(){var body=new JSONObject();body.put("paymentKey",key);body.put("orderId",providerId());body.put("totalAmount",150);body.put("currency","KRW");body.put("status","DONE");body.put("privateProviderField","not-for-storage");return body;}
    PaymentConfirmationGateway.Result confirm(){return service.confirmPayment(key,providerId(),150);}

    @BeforeEach void fixture() throws Exception {
        clearInvocations(webClientBuilder);
        when(paymentClock.millis()).thenAnswer(call->now.get());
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
        when(gateway.lookup(anyString())).thenAnswer(call->new PaymentConfirmationGateway.Result(200,receipt()));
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
    void assertData(int stock,long balance,long payments,long pointRows,long stockRows){tx.executeWithoutResult(status->{assertEquals(stock,em.find(ShopProduct.class,productId).getStock());assertEquals(balance,em.find(ShopPoint.class,pointId).getBalance());assertEquals(payments,count("ShopPaymentLog"));assertEquals(pointRows,count("ShopPointHistory"));assertEquals(stockRows,em.createQuery("select count(h) from ShopStockHistory h where h.product.id=:id",Long.class).setParameter("id",productId).getSingleResult());});}
    void assertSettled(int stock,long balance,long rows){assertData(stock,balance,rows,rows,rows);}
    void assertHeld(){assertData(98,0,1,0,1);assertEquals(PaymentApprovalLedger.REVIEW,attemptState());}
    String attemptState(){return tx.execute(status->em.createQuery("select p.status from ShopPaymentLog p where p.order.id=:id",String.class).setParameter("id",orderId).getSingleResult());}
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
    @Test void rejectedProviderDoesNotSettle() throws Exception {when(gateway.confirm(any())).thenReturn(new PaymentConfirmationGateway.Result(400,new JSONObject()));assertEquals(400,confirm().status());assertHeld();assertCreated();}
    @Test void mismatchedReceiptDoesNotSettle() throws Exception {var body=receipt();body.put("totalAmount",200);when(gateway.confirm(any())).thenReturn(new PaymentConfirmationGateway.Result(200,body));assertEquals(ErrorCode.PAYMENT_REVIEW_REQUIRED,assertThrows(CustomException.class,this::confirm).getErrorCode());assertHeld();assertCreated();}
    @Test void localFailureRollsBackAndSameReceiptCanRecoverOnce() throws Exception {
        doAnswer(call->{call.callRealMethod();throw new IllegalStateException("synthetic-local-failure");})
                .when(points).earnPoint(eq(userId),eq(7L),anyString(),any());
        assertThrows(CustomException.class,this::confirm);assertHeld();assertCreated();
        assertThrows(CustomException.class,this::confirm);
        reset(points);assertEquals(200,service.reconcile(orderId).status());assertEquals(200,confirm().status());assertSettled(98,7,1);verify(gateway,times(1)).confirm(any());verify(gateway,times(1)).lookup(key);
    }
    @Test void concurrentSameOrderApprovalsOnlyContactProviderOnce() throws Exception {
        var entered=new CountDownLatch(1);var release=new CountDownLatch(1);
        when(gateway.confirm(any())).thenAnswer(call->{entered.countDown();if(!release.await(10,TimeUnit.SECONDS))throw new IllegalStateException("Synthetic gateway wait timed out");return new PaymentConfirmationGateway.Result(200,receipt());});
        var executor=Executors.newFixedThreadPool(2);
        try {var first=executor.submit(this::confirm);assertTrue(entered.await(10,TimeUnit.SECONDS));var second=executor.submit(this::confirm);var pending=assertThrows(ExecutionException.class,()->second.get(10,TimeUnit.SECONDS));assertEquals(ErrorCode.PAYMENT_PROCESSING,((CustomException)pending.getCause()).getErrorCode());release.countDown();assertEquals(200,first.get(20,TimeUnit.SECONDS).status());}
        finally {release.countDown();executor.shutdownNow();assertTrue(executor.awaitTermination(10,TimeUnit.SECONDS));}
        assertSettled(98,7,1);verify(gateway,times(1)).confirm(any());
    }
    @Test void differentKeyCannotReplayPaidOrder() throws Exception {confirm();assertThrows(CustomException.class,()->service.confirmPayment("other-key",providerId(),150));assertSettled(98,7,1);verify(gateway,times(1)).confirm(any());}
    @Test void canceledOrderNeverReachesProvider(){tx.executeWithoutResult(status->em.find(ShopOrder.class,orderId).setStatus(ShopOrder.Status.CANCELED));assertThrows(CustomException.class,this::confirm);assertSettled(100,0,0);verifyNoInteractions(gateway);}

    @Test void missingPointAccountIsPreparedBeforeProvider() throws Exception {
        tx.executeWithoutResult(status->em.remove(em.find(ShopPoint.class,pointId)));
        when(gateway.confirm(any())).thenAnswer(call->{assertFalse(org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive());assertEquals(0L,tx.<Long>execute(status->em.createQuery("select p.balance from ShopPoint p where p.user.id=:id",Long.class).setParameter("id",userId).getSingleResult()).longValue());return new PaymentConfirmationGateway.Result(200,receipt());});
        assertEquals(200,confirm().status());
        pointId=tx.execute(status->em.createQuery("select p.id from ShopPoint p where p.user.id=:id",Long.class).setParameter("id",userId).getSingleResult());
        assertSettled(98,7,1);
    }
    @Test void rewardOverflowIsRejectedBeforeProvider() {
        tx.executeWithoutResult(status->em.find(ShopPoint.class,pointId).setBalance(Long.MAX_VALUE));
        assertEquals(ErrorCode.PAYMENT_REVIEW_REQUIRED,assertThrows(CustomException.class,this::confirm).getErrorCode());
        assertSettled(100,Long.MAX_VALUE,0);assertCreated();verifyNoInteractions(gateway);
    }

    ApprovalAttempt prepared(){var decision=ledger.begin(key,providerId(),150);assertNull(decision.error());assertNotNull(decision.ticket());return decision.ticket();}
    void expire(){now.addAndGet(120001L);}

    @Test void durableHoldIsCommittedBeforeProviderWithoutOpenTransaction() throws Exception {
        when(gateway.confirm(any())).thenAnswer(call->{
            assertFalse(org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive());
            assertData(98,0,1,0,1);assertCreated();assertEquals(PaymentApprovalLedger.PENDING,attemptState());
            return new PaymentConfirmationGateway.Result(200,receipt());
        });
        confirm();assertSettled(98,7,1);
    }
    @Test void timeoutBlocksReapprovalAndCancellationUntilLookupRecovery() throws Exception {
        when(gateway.confirm(any())).thenThrow(new java.io.IOException("Synthetic response loss"));
        assertThrows(CustomException.class,this::confirm);assertHeld();
        assertThrows(CustomException.class,this::confirm);assertThrows(CustomException.class,()->orderService.cancelOrder(orderId));
        mvc.perform(get("/api/payment/"+orderId+"/status").with(user(email).roles("USER")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.canReconcile").value(true)).andExpect(jsonPath("$.processed").value(false));
        mvc.perform(post("/api/payment/"+providerId()+"/reconcile").with(user(email).roles("USER")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.processed").value(true));
        assertSettled(98,7,1);verify(gateway,times(1)).confirm(any());verify(gateway,times(1)).lookup(key);verifyNoInteractions(webClientBuilder);
    }
    @Test void freshFacadeRecoversDurablePendingAttemptAfterLeaseExpires() throws Exception {
        prepared();var restarted=new TossConfirmService(ledger,gateway);
        assertEquals(ErrorCode.PAYMENT_PROCESSING,assertThrows(CustomException.class,()->restarted.confirmPayment(key,providerId(),150)).getErrorCode());
        expire();assertEquals(200,restarted.reconcile(orderId).status());assertSettled(98,7,1);
        verify(gateway,never()).confirm(any());verify(gateway,times(1)).lookup(key);
    }
    @Test void supersededWorkerCannotSettleOrOverwriteNewReconciliationClaim() {
        var old=prepared();expire();var current=ledger.claimReconciliation(orderId).ticket();assertNotEquals(old.claim(),current.claim());
        assertThrows(CustomException.class,()->ledger.settle(old,receipt()));ledger.markReview(old);
        assertEquals(PaymentApprovalLedger.RECONCILING,attemptState());assertData(98,0,1,0,1);
        ledger.settle(current,receipt());assertSettled(98,7,1);
    }
    @Test void missingPaymentLookupDoesNotReleaseReservedStock() throws Exception {
        prepared();expire();when(gateway.lookup(key)).thenReturn(new PaymentConfirmationGateway.Result(404,new JSONObject()));
        assertThrows(CustomException.class,()->service.reconcile(orderId));assertHeld();verify(gateway,never()).confirm(any());
    }
    @Test void provenTerminalFailureReleasesHoldOnceAndAllowsUnpaidCancellation() throws Exception {
        prepared();expire();var body=receipt();body.put("status","ABORTED");when(gateway.lookup(key)).thenReturn(new PaymentConfirmationGateway.Result(200,body));
        assertEquals(false,service.reconcile(orderId).body().get("processed"));assertEquals(PaymentApprovalLedger.DECLINED,attemptState());
        service.reconcile(orderId);assertData(100,0,1,0,2);orderService.cancelOrder(orderId);
        assertEquals(ShopOrder.Status.CANCELED,tx.execute(status->em.find(ShopOrder.class,orderId).getStatus()));
        assertData(100,0,1,0,2);verify(gateway,times(1)).lookup(key);verify(gateway,never()).confirm(any());verifyNoInteractions(webClientBuilder);
    }
    @Test void partialCancellationLookupKeepsReservationForReview() throws Exception {
        prepared();expire();var body=receipt();body.put("status","PARTIAL_CANCELED");body.put("balanceAmount",75);
        when(gateway.lookup(key)).thenReturn(new PaymentConfirmationGateway.Result(200,body));
        assertThrows(CustomException.class,()->service.reconcile(orderId));assertHeld();
    }
    @Test void reviewMarkerFailureStillLeavesRecoverableDurablePendingAttempt() throws Exception {
        when(gateway.confirm(any())).thenThrow(new java.io.IOException());doThrow(new IllegalStateException("Synthetic DB failure")).when(ledger).markReview(any());
        assertThrows(CustomException.class,this::confirm);assertEquals(PaymentApprovalLedger.PENDING,attemptState());assertData(98,0,1,0,1);
        reset(ledger);expire();new TossConfirmService(ledger,gateway).reconcile(orderId);assertSettled(98,7,1);
    }
    @Test void changedOrderSnapshotBlocksLookupAndAutomaticRecovery() throws Exception {
        prepared();expire();tx.executeWithoutResult(status->em.find(ShopOrder.class,orderId).setTotalAmount(new Money(new BigDecimal("151"),"KRW")));
        assertThrows(CustomException.class,()->service.reconcile(orderId));assertData(98,0,1,0,1);verify(gateway,never()).lookup(anyString());
    }
    @Test void concurrentReconciliationOnlyLooksUpAndSettlesOnce() throws Exception {
        prepared();expire();var entered=new CountDownLatch(1);var release=new CountDownLatch(1);
        when(gateway.lookup(key)).thenAnswer(call->{entered.countDown();if(!release.await(10,TimeUnit.SECONDS))throw new IllegalStateException("Synthetic wait timed out");return new PaymentConfirmationGateway.Result(200,receipt());});
        var executor=Executors.newFixedThreadPool(2);
        try{var first=executor.submit(()->service.reconcile(orderId));assertTrue(entered.await(10,TimeUnit.SECONDS));var other=executor.submit(()->service.reconcile(orderId));var error=assertThrows(ExecutionException.class,()->other.get(10,TimeUnit.SECONDS));assertEquals(ErrorCode.PAYMENT_PROCESSING,((CustomException)error.getCause()).getErrorCode());release.countDown();assertEquals(200,first.get(20,TimeUnit.SECONDS).status());}
        finally{release.countDown();executor.shutdownNow();assertTrue(executor.awaitTermination(10,TimeUnit.SECONDS));}
        assertSettled(98,7,1);verify(gateway,times(1)).lookup(key);verify(gateway,never()).confirm(any());
    }

    @Test void legacyPaidReceiptCanReplayWithoutNewEffects() {
        tx.executeWithoutResult(status->{var order=em.find(ShopOrder.class,orderId);order.setStatus(ShopOrder.Status.PAID);
            em.find(ShopProduct.class,productId).setStock(98);em.find(ShopPoint.class,pointId).setBalance(7L);
            em.persist(ShopPaymentLog.builder().order(order).method("TOSS").status("PAID").pgTransactionId(key).rawPayload(receipt().toJSONString()).build());});
        assertEquals(200,confirm().status());assertData(98,7,1,0,0);verifyNoInteractions(gateway);
    }
    @Test void legacyPaidLogOnCreatedOrderBlocksUnpaidCancellation() {
        tx.executeWithoutResult(status->em.persist(ShopPaymentLog.builder().order(em.find(ShopOrder.class,orderId))
                .method("TOSS").status("PAID").pgTransactionId(key).rawPayload(receipt().toJSONString()).build()));
        assertThrows(CustomException.class,()->orderService.cancelOrder(orderId));assertData(100,0,1,0,0);assertCreated();
        verifyNoInteractions(gateway,webClientBuilder);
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
