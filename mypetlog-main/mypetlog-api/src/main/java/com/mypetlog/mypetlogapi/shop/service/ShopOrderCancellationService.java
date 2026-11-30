package com.mypetlog.mypetlogapi.shop.service;

import com.mypetlog.common.core.error.CustomException;
import com.mypetlog.common.core.error.ErrorCode;
import com.mypetlog.entity.shop.ShopPaymentCancellation;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Cancellation flow (design section 4): T1 prepare (commit) -> T2 provider cancel outside any transaction -> T3 apply.
 * Deliberately not transactional: every database step is its own {@link PaymentCancellationLedger} transaction.
 * Unpaid orders finish inside T1 and never reach the provider.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ShopOrderCancellationService {
    static final String CUSTOMER_REASON = "고객 주문 취소";

    private final PaymentCancellationLedger ledger;
    private final PaymentConfirmationGateway gateway;
    private final TossCallGuard guard;

    /** Customer cancellation: CREATED and PAID only. Ownership is checked by the caller. */
    public void cancelOrder(Long orderId) {
        cancel(orderId, ShopPaymentCancellation.Requester.CUSTOMER, null, CUSTOMER_REASON);
    }

    public void cancel(Long orderId, ShopPaymentCancellation.Requester requester, Long requestedBy, String reason) {
        // Take the circuit-breaker permit first so an open circuit rejects a paid refund before T1 records anything.
        var permit = guard.tryAcquire(TossCallGuard.Call.CANCEL);
        PaymentCancellationLedger.Ticket ticket;
        try {
            ticket = ledger.prepare(orderId, requester, requestedBy, reason, permit != null).ticket();
        } catch (RuntimeException exception) {
            if (permit != null) permit.release();
            throw exception;
        }
        if (ticket == null) {
            if (permit != null) permit.release();
            return;
        }
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            // T1 joined a caller transaction and is not committed yet; never call the provider in that state.
            permit.release();
            throw new IllegalStateException("Paid cancellation must not run inside a caller transaction");
        }

        PaymentConfirmationGateway.Result result;
        try {
            result = guard.call(permit, () -> gateway.cancel(ticket.paymentKey(), ticket.idempotencyKey(), ticket.reason()));
        } catch (Exception exception) {
            log.warn("Toss cancel outcome unknown; left for reconciliation. orderId={}, cancellationId={}", ticket.orderId(), ticket.id());
            review(ticket, "transport");
            throw new CustomException(ErrorCode.CANCELLATION_REVIEW_REQUIRED);
        }

        if (result.status() == 200 && "CANCELED".equals(result.body().get("status"))) {
            apply(ticket, result);
            return;
        }
        if (result.status() >= 400 && result.status() < 500 && result.status() != 409 && result.status() != 429) {
            // A refusal is final only if the payment is still not canceled (e.g. ALREADY_CANCELED_PAYMENT is a success).
            resolveByLookup(ticket, code(result));
            return;
        }
        review(ticket, "status " + result.status());
        throw new CustomException(ErrorCode.CANCELLATION_REVIEW_REQUIRED);
    }

    /** Reconciles a REVIEW row or an expired PROCESSING row with the provider lookup. Used by the admin command processor. */
    public void reconcile(Long orderId) {
        var ticket = ledger.claimReconciliation(orderId).ticket();
        if (ticket == null) return;
        resolveByLookup(ticket, "reconcile");
    }

    private void resolveByLookup(PaymentCancellationLedger.Ticket ticket, String refusal) {
        PaymentConfirmationGateway.Result lookup;
        try {
            lookup = guard.lookup(() -> gateway.lookup(ticket.paymentKey()));
        } catch (Exception exception) {
            review(ticket, "lookup unavailable");
            throw new CustomException(ErrorCode.CANCELLATION_REVIEW_REQUIRED);
        }
        if (lookup.status() == 200 && ticket.paymentKey().equals(lookup.body().get("paymentKey"))) {
            var status = lookup.body().get("status");
            if ("CANCELED".equals(status)) {
                apply(ticket, lookup);
                return;
            }
            if ("DONE".equals(status)) {
                ledger.fail(ticket, "DONE", refusal);
                throw new CustomException(ErrorCode.REFUND_FAILED);
            }
        }
        review(ticket, "lookup status " + lookup.status());
        throw new CustomException(ErrorCode.CANCELLATION_REVIEW_REQUIRED);
    }

    private void apply(PaymentCancellationLedger.Ticket ticket, PaymentConfirmationGateway.Result result) {
        try {
            ledger.complete(ticket, result.body());
        } catch (RuntimeException exception) {
            // The provider refunded but local apply failed: keep the row for reconciliation, which re-applies.
            log.error("Refund applied at provider but not locally; left for reconciliation. orderId={}, cancellationId={}", ticket.orderId(), ticket.id());
            review(ticket, "apply failed");
            throw new CustomException(ErrorCode.CANCELLATION_REVIEW_REQUIRED);
        }
    }

    private void review(PaymentCancellationLedger.Ticket ticket, String note) {
        try {
            ledger.markReview(ticket, note);
        } catch (RuntimeException exception) {
            // The PROCESSING row stays; its lease expiry makes it reconcilable.
            log.warn("Cancellation review marker unavailable; durable row retained. orderId={}, cancellationId={}", ticket.orderId(), ticket.id());
        }
    }

    private static String code(PaymentConfirmationGateway.Result result) {
        var code = result.body() == null ? null : result.body().get("code");
        return code == null ? "status " + result.status() : code.toString();
    }
}
