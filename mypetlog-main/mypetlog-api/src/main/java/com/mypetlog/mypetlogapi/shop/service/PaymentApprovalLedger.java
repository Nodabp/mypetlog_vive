package com.mypetlog.mypetlogapi.shop.service;

import com.mypetlog.common.core.error.*;
import com.mypetlog.entity.shop.*;
import com.mypetlog.mypetlogapi.repository.shopRepository.*;
import com.mypetlog.mypetlogapi.shop.security.ShopOrderIds;
import jakarta.persistence.*;
import lombok.RequiredArgsConstructor;
import net.minidev.json.JSONObject;
import net.minidev.json.parser.JSONParser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import java.time.Clock;
import java.util.*;

@Service
@RequiredArgsConstructor
@Transactional(propagation=Propagation.REQUIRES_NEW,isolation=Isolation.READ_COMMITTED)
public class PaymentApprovalLedger {
    public static final String PENDING="APPROVAL_PENDING",REVIEW="APPROVAL_REVIEW",RECONCILING="APPROVAL_RECONCILING",DECLINED="APPROVAL_DECLINED";
    private static final long LEASE_MILLIS=120_000;
    private final ShopOrderAPIRepository orders;
    private final ShopPaymentLogRepository payments;
    private final ShopPointService points;
    private final OrderInventory inventory;
    private final EntityManager em;
    private final Clock paymentClock;
    public record Decision(ApprovalAttempt ticket,PaymentConfirmationGateway.Result cached,ErrorCode error){}
    public record Progress(String status,boolean processed,boolean canReconcile,boolean canCancelUnpaid,String message){}

    public Decision begin(String key,String providerId,long amount) {
        Long id=ShopOrderIds.parse(providerId);
        if(key==null || key.isBlank() || key.length()>100 || providerId.length()<6 || providerId.length()>64)throw invalid();
        var order=lock(id);if(OrderPaymentAmount.value(order)!=amount)throw new CustomException(ErrorCode.PAYMENT_AMOUNT_MISMATCH);
        var previous=latest(id);
        if(paidState(order)) {
            var response=cached(order,previous.orElseThrow(PaymentApprovalLedger::review));
            if(!key.equals(response.body().get("paymentKey")) || !providerId.equals(response.body().get("orderId")))throw review();
            return new Decision(null,response,null);
        }
        if(order.getStatus()!=ShopOrder.Status.CREATED)throw new CustomException(ErrorCode.ORDER_STATE_CONFLICT);
        if(previous.isPresent()) {
            var log=previous.get();
            if(active(log.getStatus())) {
                var attempt=ApprovalAttempt.read(log);
                if(attempt.leaseUntil()>paymentClock.millis())return new Decision(null,null,ErrorCode.PAYMENT_PROCESSING);
                log.setStatus(REVIEW);
            }
            return new Decision(null,null,ErrorCode.PAYMENT_REVIEW_REQUIRED);
        }
        points.prepareOrderReward(order,amount/20);
        var allocations=inventory.lock(id,true);
        var attempt=new ApprovalAttempt(null,id,key,providerId,amount,order.getUsers().getId(),used(order),
                inventory.snapshotHash(id),UUID.randomUUID().toString(),until());
        inventory.hold(order,allocations);
        var log=payments.save(ShopPaymentLog.builder().order(order).method("TOSS").status(PENDING)
                .pgTransactionId(key).rawPayload(attempt.store(null)).build());
        em.flush();
        return new Decision(ApprovalAttempt.read(log),null,null);
    }

    public boolean canDispatch(ApprovalAttempt ticket) {
        lock(ticket.orderId());var log=latest(ticket.orderId()).orElseThrow(PaymentApprovalLedger::review);
        return owned(log,ticket) && PENDING.equals(log.getStatus()) && ApprovalAttempt.read(log).leaseUntil()>paymentClock.millis();
    }

    public Decision claimReconciliation(Long id) {
        var order=lock(id);var log=latest(id).orElseThrow(PaymentApprovalLedger::review);
        if(paidState(order))return new Decision(null,cached(order,log),null);
        if(order.getStatus()!=ShopOrder.Status.CREATED)throw review();
        if(DECLINED.equals(log.getStatus())){frozen(order,ApprovalAttempt.read(log));return new Decision(null,declined(),null);}
        if(!active(log.getStatus()) && !REVIEW.equals(log.getStatus()))throw review();
        var attempt=ApprovalAttempt.read(log);frozen(order,attempt);
        if(active(log.getStatus()) && attempt.leaseUntil()>paymentClock.millis())return new Decision(null,null,ErrorCode.PAYMENT_PROCESSING);
        var claimed=attempt.leased(UUID.randomUUID().toString(),until());
        log.setStatus(RECONCILING);log.setRawPayload(claimed.store(null));em.flush();
        return new Decision(claimed,null,null);
    }

    public PaymentConfirmationGateway.Result settle(ApprovalAttempt ticket,JSONObject receipt) {
        var order=lock(ticket.orderId());var log=latest(ticket.orderId()).orElseThrow(PaymentApprovalLedger::review);
        if(paidState(order))return cached(order,log);
        requireOwned(log,ticket);if(order.getStatus()!=ShopOrder.Status.CREATED)throw review();
        var stored=ApprovalAttempt.read(log);frozen(order,stored);
        PaymentReceipt.validate(receipt,stored.key(),stored.providerId(),stored.amount(),Set.of("DONE"));
        points.prepareOrderReward(order,stored.amount()/20);
        var allocations=inventory.lock(order.getId(),false);
        inventory.finishHold(order,allocations,true);
        if(stored.amount()/20>0)points.earnPoint(order.getUsers().getId(),stored.amount()/20,"결제 포인트 적립",order);
        log.setStatus("PAID");log.setRawPayload(stored.leased(stored.claim(),0).store("DONE"));
        order.setStatus(ShopOrder.Status.PAID);em.flush();
        return PaymentReceipt.paid(stored.key(),stored.providerId(),stored.amount());
    }

    public PaymentConfirmationGateway.Result decline(ApprovalAttempt ticket,JSONObject receipt) {
        var order=lock(ticket.orderId());var log=latest(ticket.orderId()).orElseThrow(PaymentApprovalLedger::review);
        requireOwned(log,ticket);if(order.getStatus()!=ShopOrder.Status.CREATED)throw review();
        var stored=ApprovalAttempt.read(log);frozen(order,stored);
        PaymentReceipt.validate(receipt,stored.key(),stored.providerId(),stored.amount(),Set.of("ABORTED","EXPIRED","CANCELED"));
        // Keep lock ordering consistent with approval/cancellation, without granting rewards.
        points.prepareOrderReward(order,0);
        inventory.finishHold(order,inventory.lock(order.getId(),false),false);
        log.setStatus(DECLINED);log.setRawPayload(stored.leased(stored.claim(),0).store(receipt.get("status").toString()));em.flush();
        return declined();
    }

    public void markReview(ApprovalAttempt ticket) {
        lock(ticket.orderId());var log=latest(ticket.orderId()).orElseThrow(PaymentApprovalLedger::review);
        if(owned(log,ticket) && active(log.getStatus())) {
            log.setStatus(REVIEW);log.setRawPayload(ApprovalAttempt.read(log).leased(ticket.claim(),0).store(null));em.flush();
        }
    }

    public Progress progress(Long id) {
        var order=lock(id);var previous=latest(id);
        if(order.getStatus()==ShopOrder.Status.CANCELED || order.getStatus()==ShopOrder.Status.REFUNDED)
            return new Progress(order.getStatus().name(),false,false,false,"취소 또는 환불된 주문입니다.");
        if(previous.isEmpty())return new Progress("NO_ATTEMPT",false,false,order.getStatus()==ShopOrder.Status.CREATED,"아직 승인 요청이 기록되지 않았습니다.");
        var log=previous.get();
        if(paidState(order)){cached(order,log);return new Progress("PAID",true,false,false,"결제 완료가 확인되었습니다.");}
        if(DECLINED.equals(log.getStatus()))return new Progress(DECLINED,false,false,order.getStatus()==ShopOrder.Status.CREATED,"결제가 완료되지 않았습니다. 주문 취소 후 다시 주문할 수 있습니다.");
        var attempt=ApprovalAttempt.read(log);frozen(order,attempt);
        boolean available=REVIEW.equals(log.getStatus()) || (active(log.getStatus()) && attempt.leaseUntil()<=paymentClock.millis());
        return new Progress(log.getStatus(),false,available,false,available?"결제 상태 확인을 눌러 승인 결과를 조회해 주세요.":"결제 처리 중입니다. 잠시 후 상태를 새로고침해 주세요.");
    }

    @Transactional(propagation=Propagation.MANDATORY)
    public void requireCancellationAllowed(ShopOrder order) {
        var previous=latest(order.getId());if(previous.isEmpty())return;
        var log=previous.get();
        if(order.getStatus()==ShopOrder.Status.CREATED && !DECLINED.equals(log.getStatus()))throw review();
        if(active(log.getStatus()) || REVIEW.equals(log.getStatus()))throw review();
        try {var value=(JSONObject)new JSONParser().parse(log.getRawPayload());if(value.containsKey("v"))frozen(order,ApprovalAttempt.read(log));}
        catch(CustomException exception){throw exception;}
        catch(Exception exception){throw review();}
    }

    private ShopOrder lock(Long id){var order=orders.findForCancellation(id).orElseThrow(()->new CustomException(ErrorCode.NOT_FOUND));em.refresh(order,LockModeType.PESSIMISTIC_WRITE);return order;}
    private Optional<ShopPaymentLog> latest(Long id){return payments.findTopByOrderIdOrderByIdDesc(id);}
    private void frozen(ShopOrder order,ApprovalAttempt attempt){if(!order.getUsers().getId().equals(attempt.owner()) || used(order)!=attempt.used() || OrderPaymentAmount.value(order)!=attempt.amount() || !inventory.snapshotHash(order.getId()).equals(attempt.inventoryHash()))throw review();}
    private boolean owned(ShopPaymentLog log,ApprovalAttempt ticket){return Objects.equals(log.getId(),ticket.id()) && ApprovalAttempt.read(log).claim().equals(ticket.claim());}
    private void requireOwned(ShopPaymentLog log,ApprovalAttempt ticket){if(!owned(log,ticket) || !active(log.getStatus()))throw review();}
    private long until(){return Math.addExact(paymentClock.millis(),LEASE_MILLIS);}
    private static boolean active(String status){return PENDING.equals(status)||RECONCILING.equals(status);}
    private static long used(ShopOrder order){return order.getUsedPoint()==null?0:order.getUsedPoint();}
    private static boolean paidState(ShopOrder order){return Set.of(ShopOrder.Status.PAID,ShopOrder.Status.PACKING,ShopOrder.Status.SHIPPED,ShopOrder.Status.DELIVERED).contains(order.getStatus());}
    private PaymentConfirmationGateway.Result cached(ShopOrder order,ShopPaymentLog log) {
        if(!"PAID".equals(log.getStatus()))throw review();
        try {
            var raw=(JSONObject)new JSONParser().parse(log.getRawPayload());
            if(raw.containsKey("v")){if(!"DONE".equals(raw.get("s")))throw review();var attempt=ApprovalAttempt.read(log);frozen(order,attempt);return PaymentReceipt.paid(attempt.key(),attempt.providerId(),attempt.amount());}
            String id=(String)raw.get("orderId");if(!ShopOrderIds.parse(id).equals(order.getId()))throw review();
            PaymentReceipt.validate(raw,log.getPgTransactionId(),id,OrderPaymentAmount.value(order),Set.of("DONE"));
            return PaymentReceipt.paid(log.getPgTransactionId(),id,OrderPaymentAmount.value(order));
        } catch(Exception exception){throw review();}
    }
    private static PaymentConfirmationGateway.Result declined(){var body=new JSONObject();body.put("processed",false);body.put("status",DECLINED);body.put("message","결제가 완료되지 않았습니다. 주문 취소 후 다시 주문할 수 있습니다.");return new PaymentConfirmationGateway.Result(200,body);}
    private static CustomException review(){return new CustomException(ErrorCode.PAYMENT_REVIEW_REQUIRED);}
    private static CustomException invalid(){return new CustomException(ErrorCode.INVALID_INPUT);}
}
