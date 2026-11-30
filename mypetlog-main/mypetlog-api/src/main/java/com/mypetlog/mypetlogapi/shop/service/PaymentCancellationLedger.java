package com.mypetlog.mypetlogapi.shop.service;

import com.mypetlog.common.core.error.CustomException;
import com.mypetlog.common.core.error.ErrorCode;
import com.mypetlog.entity.shop.ShopOrder;
import com.mypetlog.entity.shop.ShopPaymentCancellation;
import com.mypetlog.entity.shop.ShopPaymentLog;
import com.mypetlog.entity.shop.coupon.ShopCouponIssue;
import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogapi.repository.shopRepository.*;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import lombok.RequiredArgsConstructor;
import net.minidev.json.JSONObject;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;

/**
 * Database steps of a cancellation (design section 4.2). Each public method is one short transaction:
 * T1 {@link #prepare}, T3 {@link #complete}/{@link #fail}/{@link #markReview}, and {@link #claimReconciliation}.
 * The provider call between them runs outside any transaction in {@link ShopOrderCancellationService}.
 * Lock order everywhere: order, cancellation row, coupon, points, products by ascending id.
 */
@Service
@RequiredArgsConstructor
@Transactional(isolation = Isolation.READ_COMMITTED)
public class PaymentCancellationLedger {
    static final long LEASE_SECONDS = 120;
    private static final Set<ShopOrder.Status> CUSTOMER_CANCELABLE = Set.of(ShopOrder.Status.CREATED, ShopOrder.Status.PAID);
    private static final Set<ShopOrder.Status> ADMIN_CANCELABLE = Set.of(ShopOrder.Status.CREATED, ShopOrder.Status.PAID, ShopOrder.Status.PACKING);
    private static final Set<ShopOrder.Status> REFUNDABLE = Set.of(ShopOrder.Status.PAID, ShopOrder.Status.PACKING);

    private final ShopOrderAPIRepository orders;
    private final ShopPaymentCancellationRepository cancellations;
    private final ShopPaymentLogRepository payments;
    private final ShopCouponIssueAPIRepository coupons;
    private final ShopPointService points;
    private final OrderInventory inventory;
    private final PaymentApprovalLedger approvals;
    private final EntityManager em;
    private final Clock paymentClock;

    /** What T2 needs; the claim token proves this caller still owns the row when it comes back. */
    public record Ticket(Long id, Long orderId, String paymentKey, String idempotencyKey, String claim, long amount, String reason) {}

    /** ticket == null means nothing remains for the provider (already canceled, or unpaid order canceled locally). */
    public record Prepared(Ticket ticket) {}

    /** T1. Validates everything that could fail after a provider refund, then commits a PROCESSING row. */
    public Prepared prepare(Long orderId, ShopPaymentCancellation.Requester requester, Long requestedBy, String reason, boolean providerAvailable) {
        if (reason == null || reason.isBlank() || reason.length() > 200) throw new CustomException(ErrorCode.INVALID_INPUT);
        var order = lock(orderId);
        if (order.getStatus() == ShopOrder.Status.CANCELED || order.getStatus() == ShopOrder.Status.REFUNDED) return new Prepared(null);
        var allowed = requester == ShopPaymentCancellation.Requester.ADMIN ? ADMIN_CANCELABLE : CUSTOMER_CANCELABLE;
        if (!allowed.contains(order.getStatus())) throw new CustomException(ErrorCode.ORDER_STATE_CONFLICT);
        var existing = cancellations.findForUpdateByOrderId(orderId);
        // Design 3.2: only an administrator may reopen a provider-refused (FAILED) row, reusing it for a new request.
        ShopPaymentCancellation reopen = null;
        if (existing.isPresent()) {
            if (existing.get().getStatus() == ShopPaymentCancellation.Status.FAILED && requester == ShopPaymentCancellation.Requester.ADMIN)
                reopen = existing.get();
            else throw activeError(existing.get());
        }
        approvals.requireCancellationAllowed(order);
        var coupon = lockCoupon(order);

        if (order.getStatus() == ShopOrder.Status.CREATED) {
            // No money moved: finish locally in this transaction (unchanged behaviour).
            points.refundOrderPoints(order);
            restore(coupon);
            order.setStatus(ShopOrder.Status.CANCELED);
            return new Prepared(null);
        }

        if (!providerAvailable) throw new CustomException(ErrorCode.PAYMENT_PROVIDER_UNAVAILABLE);
        points.verifyOrderPointsRefundable(order);
        inventory.lock(orderId, false);
        var paid = payments.findTopByOrderIdOrderByIdDesc(orderId)
                .filter(log -> "PAID".equals(log.getStatus()) && log.getPgTransactionId() != null && !log.getPgTransactionId().isBlank())
                .orElseThrow(() -> new CustomException(ErrorCode.PAYMENT_REVIEW_REQUIRED));
        long amount = OrderPaymentAmount.value(order);
        Long actor = requestedBy != null ? requestedBy : order.getUsers().getId();
        if (reopen != null) {
            // New idempotency key: the provider would replay the first (refused) response for the old one.
            reopen.setRequesterType(requester);
            reopen.setRequestedBy(em.getReference(Users.class, actor));
            reopen.setReason(reason);
            reopen.setAmount(amount);
            reopen.setPaymentKey(paid.getPgTransactionId());
            reopen.setStatus(ShopPaymentCancellation.Status.PROCESSING);
            reopen.setClaimToken(UUID.randomUUID().toString());
            reopen.setLeaseUntil(leaseEnd());
            reopen.setIdempotencyKey(UUID.randomUUID().toString());
            reopen.setAttempts(reopen.getAttempts() + 1);
            reopen.setPgStatus(null);
            reopen.setPgSummary(null);
            em.flush();
            return new Prepared(ticket(reopen));
        }
        var row = cancellations.save(ShopPaymentCancellation.builder()
                .order(order).requesterType(requester).requestedBy(em.getReference(Users.class, actor))
                .reason(reason).amount(amount).paymentKey(paid.getPgTransactionId())
                .status(ShopPaymentCancellation.Status.PROCESSING)
                .claimToken(UUID.randomUUID().toString()).leaseUntil(leaseEnd())
                .idempotencyKey(UUID.randomUUID().toString()).attempts(1).build());
        em.flush();
        return new Prepared(ticket(row));
    }

    /** T3 success. Only reversible-by-design local changes: stock, coupon, points, logs, statuses. */
    public void complete(Ticket ticket, JSONObject receipt) {
        var order = lock(ticket.orderId());
        var row = owned(ticket);
        if (!REFUNDABLE.contains(order.getStatus())) throw review();
        if (!ticket.paymentKey().equals(receipt.get("paymentKey")) || !"CANCELED".equals(receipt.get("status"))) throw review();
        var total = receipt.get("totalAmount");
        if (total != null && (!(total instanceof Number) || new BigDecimal(total.toString()).compareTo(BigDecimal.valueOf(ticket.amount())) != 0)) throw review();
        var coupon = lockCoupon(order);
        points.refundOrderPoints(order);
        var allocations = inventory.lock(order.getId(), false);
        inventory.apply(order, allocations, false);
        restore(coupon);
        payments.save(ShopPaymentLog.builder().order(order).method("TOSS").status("REFUNDED")
                .pgTransactionId(ticket.paymentKey()).rawPayload(summary("CANCELED", ticket.amount())).build());
        order.setStatus(ShopOrder.Status.REFUNDED);
        row.setStatus(ShopPaymentCancellation.Status.SUCCEEDED);
        row.setPgStatus("CANCELED");
        row.setPgSummary(summary("CANCELED", ticket.amount()));
        row.setLeaseUntil(now());
        em.flush();
    }

    /** The provider refused and its lookup still shows the payment as not canceled. The order is untouched. */
    public void fail(Ticket ticket, String providerStatus, String providerCode) {
        lock(ticket.orderId());
        var row = owned(ticket);
        row.setStatus(ShopPaymentCancellation.Status.FAILED);
        row.setPgStatus(clip(providerStatus, 40));
        row.setPgSummary(clip(providerCode, 400));
        row.setLeaseUntil(now());
        em.flush();
    }

    /** Outcome unknown (timeout, 5xx, unexpected body, or a T3 failure): leave it for lookup reconciliation. */
    public void markReview(Ticket ticket, String note) {
        lock(ticket.orderId());
        var row = cancellations.findForUpdateByOrderId(ticket.orderId()).orElseThrow(PaymentCancellationLedger::review);
        if (!row.getId().equals(ticket.id()) || !row.getClaimToken().equals(ticket.claim())
                || row.getStatus() != ShopPaymentCancellation.Status.PROCESSING) return;
        row.setStatus(ShopPaymentCancellation.Status.REVIEW);
        row.setPgSummary(clip(note, 400));
        row.setLeaseUntil(now());
        em.flush();
    }

    /** Claims a REVIEW row or a PROCESSING row whose lease ended. ticket == null means it already succeeded. */
    public Prepared claimReconciliation(Long orderId) {
        lock(orderId);
        var row = cancellations.findForUpdateByOrderId(orderId).orElseThrow(() -> new CustomException(ErrorCode.NOT_FOUND));
        switch (row.getStatus()) {
            case SUCCEEDED -> {return new Prepared(null);}
            case FAILED -> throw new CustomException(ErrorCode.REFUND_FAILED);
            case PROCESSING -> {if (row.getLeaseUntil().isAfter(now())) throw new CustomException(ErrorCode.REFUND_PROCESSING);}
            case REVIEW -> {}
            default -> throw review();
        }
        row.setStatus(ShopPaymentCancellation.Status.PROCESSING);
        row.setClaimToken(UUID.randomUUID().toString());
        row.setLeaseUntil(leaseEnd());
        row.setAttempts(row.getAttempts() + 1);
        em.flush();
        return new Prepared(ticket(row));
    }

    private ShopPaymentCancellation owned(Ticket ticket) {
        var row = cancellations.findForUpdateByOrderId(ticket.orderId()).orElseThrow(PaymentCancellationLedger::review);
        if (!row.getId().equals(ticket.id()) || !row.getClaimToken().equals(ticket.claim())
                || row.getStatus() != ShopPaymentCancellation.Status.PROCESSING) throw review();
        return row;
    }

    private ShopOrder lock(Long id) {
        var order = orders.findForCancellation(id).orElseThrow(() -> new CustomException(ErrorCode.NOT_FOUND));
        // Ownership checks/OSIV may already have loaded an older state in this context.
        em.refresh(order, LockModeType.PESSIMISTIC_WRITE);
        return order;
    }

    private ShopCouponIssue lockCoupon(ShopOrder order) {
        if (order.getCouponIssue() == null) return null;
        var coupon = coupons.findForUpdate(order.getCouponIssue().getId()).orElseThrow(() -> new CustomException(ErrorCode.COUPON_NOT_FOUND));
        em.refresh(coupon, LockModeType.PESSIMISTIC_WRITE);
        if (!order.getUsers().getId().equals(coupon.getUser().getId())
                || coupon.getOrder() == null || !order.getId().equals(coupon.getOrder().getId()))
            throw new CustomException(ErrorCode.COUPON_UNAVAILABLE);
        return coupon;
    }

    private static void restore(ShopCouponIssue coupon) {
        if (coupon == null || !Boolean.TRUE.equals(coupon.getUsed())) return;
        coupon.setUsed(false);
        coupon.setUsedAt(null);
        coupon.setOrder(null);
    }

    private CustomException activeError(ShopPaymentCancellation row) {
        return switch (row.getStatus()) {
            case PROCESSING -> row.getLeaseUntil().isAfter(now())
                    ? new CustomException(ErrorCode.REFUND_PROCESSING) : new CustomException(ErrorCode.CANCELLATION_REVIEW_REQUIRED);
            case REVIEW -> new CustomException(ErrorCode.CANCELLATION_REVIEW_REQUIRED);
            case FAILED -> new CustomException(ErrorCode.REFUND_FAILED);
            default -> review(); // SUCCEEDED or REQUESTED while the order is not refunded: inconsistent
        };
    }

    private static Ticket ticket(ShopPaymentCancellation row) {
        return new Ticket(row.getId(), row.getOrder().getId(), row.getPaymentKey(), row.getIdempotencyKey(),
                row.getClaimToken(), row.getAmount(), row.getReason());
    }

    private static String summary(String status, long amount) {
        var value = new JSONObject();
        value.put("status", status);
        value.put("cancelAmount", amount);
        return value.toJSONString();
    }

    private static String clip(String value, int max) {return value == null ? null : value.length() <= max ? value : value.substring(0, max);}
    // Same time source as the approval ledger (paymentClock.millis()), stored in the server's zone like BaseEntity timestamps.
    private LocalDateTime now() {return LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(paymentClock.millis()), java.time.ZoneId.systemDefault());}
    private LocalDateTime leaseEnd() {return now().plusSeconds(LEASE_SECONDS);}
    private static CustomException review() {return new CustomException(ErrorCode.CANCELLATION_REVIEW_REQUIRED);}
}
