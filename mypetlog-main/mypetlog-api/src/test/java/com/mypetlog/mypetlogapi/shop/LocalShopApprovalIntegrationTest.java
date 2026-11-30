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
@SpringBootTest(properties={"spring.jpa.hibernate.ddl-auto=validate","mypetlog.admin-commands.enabled=false"})
@AutoConfigureMockMvc(print=MockMvcPrint.NONE)
class LocalShopApprovalIntegrationTest {
    static {if(!"jdbc:mysql://127.0.0.1:13306/mypetlog_integration".equals(System.getenv("SPRING_DATASOURCE_URL")))throw new IllegalStateException("Dedicated local DB required");}
    @Autowired EntityManager em;
    @Autowired PlatformTransactionManager transactionManager;
    @Autowired TossConfirmService service;
    @Autowired ShopOrderCancellationService orderService;
    @Autowired TossCallGuard guard;
    @Autowired AdminCommandProcessor processor;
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
        for(var call:TossCallGuard.Call.values())guard.breaker(call).reset();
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
            em.createQuery("delete from AdminCommand c where c.targetId in :ids").setParameter("ids",ids).executeUpdate();
            for(String entity:List.of("ShopPaymentCancellation","ShopPaymentLog","ShopOrderItem"))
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
        prepared();var restarted=new TossConfirmService(ledger,gateway,guard);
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
        reset(ledger);expire();new TossConfirmService(ledger,gateway,guard).reconcile(orderId);assertSettled(98,7,1);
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

    // ---- Paid cancellation (design section 4): T1 commit -> provider outside a transaction -> T3 apply ----
    JSONObject canceled(){var body=receipt();body.put("status","CANCELED");body.put("balanceAmount",0);return body;}
    void paid(){assertEquals(200,confirm().status());assertSettled(98,7,1);}
    ShopPaymentCancellation cancellation(){return tx.execute(status->em.createQuery("select c from ShopPaymentCancellation c where c.order.id=:id",ShopPaymentCancellation.class).setParameter("id",orderId).getResultStream().findFirst().orElse(null));}
    ShopOrder.Status orderState(){return tx.execute(status->em.find(ShopOrder.class,orderId).getStatus());}
    void assertRefunded(){assertEquals(ShopOrder.Status.REFUNDED,orderState());assertData(100,0,2,2,2);assertEquals(ShopPaymentCancellation.Status.SUCCEEDED,cancellation().getStatus());}
    void assertStillPaid(){assertEquals(ShopOrder.Status.PAID,orderState());assertSettled(98,7,1);}
    ErrorCode cancelError(){return assertThrows(CustomException.class,()->orderService.cancelOrder(orderId)).getErrorCode();}
    void setLease(java.time.LocalDateTime until){tx.executeWithoutResult(status->{var row=em.createQuery("select c from ShopPaymentCancellation c where c.order.id=:id",ShopPaymentCancellation.class).setParameter("id",orderId).getSingleResult();row.setStatus(ShopPaymentCancellation.Status.PROCESSING);row.setLeaseUntil(until);});}

    @Test void paidCancellationCommitsLedgerBeforeProviderAndRestoresOnce() throws Exception {
        paid();
        when(gateway.cancel(eq(key),anyString(),anyString())).thenAnswer(call->{
            assertFalse(org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive());
            var row=cancellation();assertEquals(ShopPaymentCancellation.Status.PROCESSING,row.getStatus());assertEquals(row.getIdempotencyKey(),call.getArgument(1));
            assertEquals(150L,row.getAmount());assertStillPaid();
            return new PaymentConfirmationGateway.Result(200,canceled());
        });
        for(int i=0;i<2;i++)mvc.perform(post("/api/order/items/"+providerId()+"/cancel").with(user(email).roles("USER"))).andExpect(status().isOk());
        assertRefunded();verify(gateway,times(1)).cancel(eq(key),anyString(),anyString());verify(gateway,never()).lookup(anyString());
        tx.executeWithoutResult(status->{var log=em.createQuery("select p from ShopPaymentLog p where p.order.id=:id and p.status='REFUNDED'",ShopPaymentLog.class).setParameter("id",orderId).getSingleResult();assertFalse(log.getRawPayload().contains("privateProviderField"));});
    }
    @Test void cancelTimeoutLeavesReviewThenLookupReconciliationRefunds() throws Exception {
        paid();when(gateway.cancel(anyString(),anyString(),anyString())).thenThrow(new java.io.IOException("Synthetic response loss"));
        mvc.perform(post("/api/order/items/"+providerId()+"/cancel").with(user(email).roles("USER"))).andExpect(status().isConflict());
        assertEquals(ShopPaymentCancellation.Status.REVIEW,cancellation().getStatus());assertStillPaid();
        assertEquals(ErrorCode.CANCELLATION_REVIEW_REQUIRED,cancelError());verify(gateway,times(1)).cancel(anyString(),anyString(),anyString());
        when(gateway.lookup(key)).thenReturn(new PaymentConfirmationGateway.Result(200,canceled()));
        orderService.reconcile(orderId);assertRefunded();assertEquals(2,cancellation().getAttempts());
        verify(gateway,times(1)).cancel(anyString(),anyString(),anyString());
    }
    @Test void localApplyFailureAfterProviderRefundIsReappliedByReconciliation() throws Exception {
        paid();when(gateway.cancel(anyString(),anyString(),anyString())).thenReturn(new PaymentConfirmationGateway.Result(200,canceled()));
        doThrow(new IllegalStateException("Synthetic local failure")).doCallRealMethod().when(points).refundOrderPoints(any());
        assertEquals(ErrorCode.CANCELLATION_REVIEW_REQUIRED,cancelError());
        assertEquals(ShopPaymentCancellation.Status.REVIEW,cancellation().getStatus());assertStillPaid();
        when(gateway.lookup(key)).thenReturn(new PaymentConfirmationGateway.Result(200,canceled()));
        orderService.reconcile(orderId);assertRefunded();verify(gateway,times(1)).cancel(anyString(),anyString(),anyString());
    }
    @Test void processingRowIsReconcilableOnlyAfterItsLeaseEnds() throws Exception {
        paid();when(gateway.cancel(anyString(),anyString(),anyString())).thenThrow(new java.io.IOException("Synthetic"));
        assertEquals(ErrorCode.CANCELLATION_REVIEW_REQUIRED,cancelError());
        // Simulates a crash after T1 (no review marker): the row stays PROCESSING until its lease ends.
        setLease(java.time.LocalDateTime.now().plusMinutes(5));
        assertEquals(ErrorCode.REFUND_PROCESSING,assertThrows(CustomException.class,()->orderService.reconcile(orderId)).getErrorCode());
        assertEquals(ErrorCode.REFUND_PROCESSING,cancelError());
        setLease(java.time.LocalDateTime.now().minusSeconds(1));
        when(gateway.lookup(key)).thenReturn(new PaymentConfirmationGateway.Result(200,canceled()));
        orderService.reconcile(orderId);assertRefunded();
    }
    @Test void concurrentDoubleCancellationContactsProviderOnce() throws Exception {
        paid();var entered=new CountDownLatch(1);var release=new CountDownLatch(1);
        when(gateway.cancel(anyString(),anyString(),anyString())).thenAnswer(call->{entered.countDown();if(!release.await(10,TimeUnit.SECONDS))throw new IllegalStateException("Synthetic wait timed out");return new PaymentConfirmationGateway.Result(200,canceled());});
        var executor=Executors.newFixedThreadPool(2);
        try {var first=executor.submit(()->{orderService.cancelOrder(orderId);return null;});assertTrue(entered.await(10,TimeUnit.SECONDS));
            var second=executor.submit(()->{orderService.cancelOrder(orderId);return null;});var error=assertThrows(ExecutionException.class,()->second.get(10,TimeUnit.SECONDS));
            assertEquals(ErrorCode.REFUND_PROCESSING,((CustomException)error.getCause()).getErrorCode());release.countDown();first.get(20,TimeUnit.SECONDS);}
        finally {release.countDown();executor.shutdownNow();assertTrue(executor.awaitTermination(10,TimeUnit.SECONDS));}
        assertRefunded();verify(gateway,times(1)).cancel(anyString(),anyString(),anyString());
    }
    @Test void duplicateLedgerRowIsRejectedByUniqueOrder() throws Exception {
        paid();when(gateway.cancel(anyString(),anyString(),anyString())).thenThrow(new java.io.IOException("Synthetic"));
        assertEquals(ErrorCode.CANCELLATION_REVIEW_REQUIRED,cancelError());
        var violation=assertThrows(org.hibernate.exception.ConstraintViolationException.class,()->tx.executeWithoutResult(status->{
            em.persist(ShopPaymentCancellation.builder().order(em.find(ShopOrder.class,orderId)).requesterType(ShopPaymentCancellation.Requester.CUSTOMER)
                    .requestedBy(em.find(Users.class,userId)).reason("duplicate").amount(150L).paymentKey(key).status(ShopPaymentCancellation.Status.PROCESSING)
                    .claimToken(UUID.randomUUID().toString()).leaseUntil(java.time.LocalDateTime.now()).idempotencyKey(UUID.randomUUID().toString()).attempts(1).build());
            em.flush();}));
        assertTrue(violation.getConstraintName().endsWith("uq_payment_cancellation_order"));
    }
    @Test void insufficientRewardBalanceIsRejectedBeforeProvider() throws Exception {
        paid();tx.executeWithoutResult(status->em.find(ShopPoint.class,pointId).setBalance(0L));
        assertEquals(ErrorCode.REFUND_REVIEW_REQUIRED,cancelError());
        assertNull(cancellation());assertEquals(ShopOrder.Status.PAID,orderState());verify(gateway,never()).cancel(anyString(),anyString(),anyString());
    }
    @Test void openCircuitRejectsPaidCancellationBeforeLedger() throws Exception {
        paid();guard.breaker(TossCallGuard.Call.CANCEL).transitionToOpenState();
        assertEquals(ErrorCode.PAYMENT_PROVIDER_UNAVAILABLE,cancelError());
        assertNull(cancellation());assertStillPaid();verify(gateway,never()).cancel(anyString(),anyString(),anyString());
    }
    @Test void openCircuitStillAllowsUnpaidCancellation() {
        guard.breaker(TossCallGuard.Call.CANCEL).transitionToOpenState();
        orderService.cancelOrder(orderId);assertEquals(ShopOrder.Status.CANCELED,orderState());assertNull(cancellation());
    }
    @Test void providerRefusalWithPaymentStillDoneFailsWithoutRetry() throws Exception {
        paid();var refusal=new JSONObject();refusal.put("code","NOT_CANCELABLE_PAYMENT");
        when(gateway.cancel(anyString(),anyString(),anyString())).thenReturn(new PaymentConfirmationGateway.Result(400,refusal));
        assertEquals(ErrorCode.REFUND_FAILED,cancelError());
        var row=cancellation();assertEquals(ShopPaymentCancellation.Status.FAILED,row.getStatus());assertEquals("NOT_CANCELABLE_PAYMENT",row.getPgSummary());assertStillPaid();
        assertEquals(ErrorCode.REFUND_FAILED,cancelError());verify(gateway,times(1)).cancel(anyString(),anyString(),anyString());verify(gateway,times(1)).lookup(key);
    }
    @Test void alreadyCanceledRefusalIsConfirmedByLookupAndApplied() throws Exception {
        paid();var refusal=new JSONObject();refusal.put("code","ALREADY_CANCELED_PAYMENT");
        when(gateway.cancel(anyString(),anyString(),anyString())).thenReturn(new PaymentConfirmationGateway.Result(400,refusal));
        when(gateway.lookup(key)).thenReturn(new PaymentConfirmationGateway.Result(200,canceled()));
        orderService.cancelOrder(orderId);assertRefunded();
    }
    @Test void packingOrderIsRefundableByAdminOnly() throws Exception {
        paid();tx.executeWithoutResult(status->em.find(ShopOrder.class,orderId).setStatus(ShopOrder.Status.PACKING));
        assertEquals(ErrorCode.ORDER_STATE_CONFLICT,cancelError());verify(gateway,never()).cancel(anyString(),anyString(),anyString());
        when(gateway.cancel(anyString(),anyString(),anyString())).thenReturn(new PaymentConfirmationGateway.Result(200,canceled()));
        orderService.cancel(orderId,ShopPaymentCancellation.Requester.ADMIN,userId,"관리자 환불");
        assertRefunded();assertEquals(ShopPaymentCancellation.Requester.ADMIN,cancellation().getRequesterType());
    }

    // ---- Admin command queue (design section 5, S3) ----
    Long command(AdminCommand.Type type,String requestKey,String payload){return tx.execute(status->{var c=AdminCommand.builder().type(type).targetId(orderId).payload(payload)
            .requestedBy(em.getReference(Users.class,userId)).requestKey(requestKey).status(AdminCommand.Status.QUEUED).attempts(0).build();em.persist(c);em.flush();return c.getId();});}
    AdminCommand command(Long id){return tx.execute(status->em.find(AdminCommand.class,id));}
    void stubRefund() throws Exception {when(gateway.cancel(anyString(),anyString(),anyString())).thenReturn(new PaymentConfirmationGateway.Result(200,canceled()));}

    @Test void adminRefundCommandRunsThroughFakeTossToRefunded() throws Exception {
        paid();stubRefund();
        var id=command(AdminCommand.Type.ORDER_REFUND,"refund-key-0001","{\"reason\":\"고객 요청 환불\"}");
        assertEquals(1,processor.processOnce());
        var done=command(id);assertEquals(AdminCommand.Status.DONE,done.getStatus());assertEquals("OK",done.getResultCode());assertEquals(1,done.getAttempts());assertNotNull(done.getFinishedAt());
        assertRefunded();var row=cancellation();assertEquals(ShopPaymentCancellation.Requester.ADMIN,row.getRequesterType());assertEquals("고객 요청 환불",row.getReason());
        verify(gateway,times(1)).cancel(eq(key),anyString(),eq("고객 요청 환불"));assertEquals(0,processor.processOnce());
    }
    @Test void concurrentProcessorsRunOneCommandOnce() throws Exception {
        paid();stubRefund();var id=command(AdminCommand.Type.ORDER_REFUND,"refund-key-0002",null);
        var start=new CountDownLatch(1);var executor=Executors.newFixedThreadPool(2);
        try {
            var runs=new ArrayList<Future<Integer>>();
            for(int i=0;i<2;i++)runs.add(executor.submit(()->{start.await();return processor.processOnce();}));
            start.countDown();int total=0;for(var run:runs)total+=run.get(30,TimeUnit.SECONDS);
            assertEquals(1,total);
        } finally {start.countDown();executor.shutdownNow();assertTrue(executor.awaitTermination(10,TimeUnit.SECONDS));}
        assertEquals(AdminCommand.Status.DONE,command(id).getStatus());assertEquals(1,command(id).getAttempts());
        assertRefunded();verify(gateway,times(1)).cancel(eq(key),anyString(),anyString());
    }
    @Test void duplicateRequestKeyCreatesOneCommand() {
        var first=command(AdminCommand.Type.ORDER_REFUND,"refund-key-0003",null);assertNotNull(first);
        assertThrows(RuntimeException.class,()->command(AdminCommand.Type.ORDER_REFUND,"refund-key-0003",null));
        command(AdminCommand.Type.PAYMENT_RECONCILE,"refund-key-0003",null);
        long total=tx.execute(status->em.createQuery("select count(c) from AdminCommand c where c.targetId=:id",Long.class).setParameter("id",orderId).getSingleResult());
        assertEquals(2L,total);
    }
    @Test void transientErrorsRetryWithBackoffAndFailAfterFiveAttempts() throws Exception {
        paid();when(gateway.cancel(anyString(),anyString(),anyString())).thenThrow(new java.io.IOException("Synthetic response loss"));
        assertEquals(ErrorCode.CANCELLATION_REVIEW_REQUIRED,cancelError());assertEquals(ShopPaymentCancellation.Status.REVIEW,cancellation().getStatus());
        when(gateway.lookup(key)).thenThrow(new java.io.IOException("Synthetic provider outage"));
        var id=command(AdminCommand.Type.CANCELLATION_RECONCILE,"reconcile-key-0001",null);
        for(int attempt=1;attempt<=4;attempt++){
            assertEquals(1,processor.processOnce());
            var queued=command(id);assertEquals(AdminCommand.Status.QUEUED,queued.getStatus());assertEquals(attempt,queued.getAttempts());assertEquals("CANCELLATION_REVIEW_REQUIRED",queued.getResultCode());
            assertEquals(0,processor.processOnce(),"backoff must hold the command back");
            now.addAndGet(3600_000);
        }
        assertEquals(1,processor.processOnce());
        var failed=command(id);assertEquals(AdminCommand.Status.FAILED,failed.getStatus());assertEquals(5,failed.getAttempts());assertEquals("RETRY_EXHAUSTED",failed.getResultCode());
        now.addAndGet(3600_000);assertEquals(0,processor.processOnce());verify(gateway,times(5)).lookup(key);assertStillPaid();
    }
    @Test void transientErrorThenSuccessReconcilesRefund() throws Exception {
        paid();when(gateway.cancel(anyString(),anyString(),anyString())).thenThrow(new java.io.IOException("Synthetic response loss"));
        assertEquals(ErrorCode.CANCELLATION_REVIEW_REQUIRED,cancelError());
        when(gateway.lookup(key)).thenThrow(new java.io.IOException("Synthetic provider outage"));
        var id=command(AdminCommand.Type.CANCELLATION_RECONCILE,"reconcile-key-0002",null);
        assertEquals(1,processor.processOnce());assertEquals(AdminCommand.Status.QUEUED,command(id).getStatus());
        doReturn(new PaymentConfirmationGateway.Result(200,canceled())).when(gateway).lookup(key);now.addAndGet(3600_000);
        assertEquals(1,processor.processOnce());assertEquals(AdminCommand.Status.DONE,command(id).getStatus());assertEquals(2,command(id).getAttempts());assertRefunded();
    }
    @Test void businessErrorFailsWithoutRetry() throws Exception {
        tx.executeWithoutResult(status->em.find(ShopOrder.class,orderId).setStatus(ShopOrder.Status.SHIPPED));
        var id=command(AdminCommand.Type.ORDER_REFUND,"refund-key-0004",null);
        assertEquals(1,processor.processOnce());
        var failed=command(id);assertEquals(AdminCommand.Status.FAILED,failed.getStatus());assertEquals("ORDER_STATE_CONFLICT",failed.getResultCode());assertEquals(1,failed.getAttempts());
        now.addAndGet(3600_000);assertEquals(0,processor.processOnce());verifyNoInteractions(gateway);
    }
    @Test void expiredRunningCommandWithNoAttemptsLeftFailsInsteadOfRunning() throws Exception {
        var id=command(AdminCommand.Type.CANCELLATION_RECONCILE,"reconcile-key-0003",null);
        tx.executeWithoutResult(status->{var c=em.find(AdminCommand.class,id);c.setStatus(AdminCommand.Status.RUNNING);c.setClaimToken("crashed");c.setAttempts(AdminCommand.MAX_ATTEMPTS);
            c.setLeaseUntil(java.time.LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(now.get()-1000),java.time.ZoneId.systemDefault()));});
        assertEquals(0,processor.processOnce());
        var failed=command(id);assertEquals(AdminCommand.Status.FAILED,failed.getStatus());assertEquals("ATTEMPTS_EXHAUSTED",failed.getResultCode());verifyNoInteractions(gateway);
    }
    @Test void providerRefusedLedgerIsReopenedOnlyByAdminRefund() throws Exception {
        paid();var refusal=new JSONObject();refusal.put("code","REJECT_CANCEL_PAYMENT");
        when(gateway.cancel(anyString(),anyString(),anyString())).thenReturn(new PaymentConfirmationGateway.Result(400,refusal));
        when(gateway.lookup(key)).thenReturn(new PaymentConfirmationGateway.Result(200,receipt()));
        assertEquals(ErrorCode.REFUND_FAILED,cancelError());var refused=cancellation();assertEquals(ShopPaymentCancellation.Status.FAILED,refused.getStatus());
        assertEquals(ErrorCode.REFUND_FAILED,cancelError());
        stubRefund();var id=command(AdminCommand.Type.ORDER_REFUND,"refund-key-0005","{\"reason\":\"재요청\"}");
        assertEquals(1,processor.processOnce());assertEquals(AdminCommand.Status.DONE,command(id).getStatus());
        assertRefunded();var reopened=cancellation();assertEquals(refused.getId(),reopened.getId());assertNotEquals(refused.getIdempotencyKey(),reopened.getIdempotencyKey());
        assertEquals(2,reopened.getAttempts());assertEquals(ShopPaymentCancellation.Requester.ADMIN,reopened.getRequesterType());
    }
}
