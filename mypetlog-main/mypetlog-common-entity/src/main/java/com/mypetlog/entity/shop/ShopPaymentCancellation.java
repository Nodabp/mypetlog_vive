package com.mypetlog.entity.shop;

import com.mypetlog.entity.base.BaseEntity;
import com.mypetlog.entity.user.Users;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Full-cancellation ledger, one row per order (unique order_id).
 * Committed before the provider call so every provider request has a durable record to reconcile.
 */
@Entity
@Table(name = "shop_payment_cancellations")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ShopPaymentCancellation extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", nullable = false)
    private ShopOrder order;

    @Enumerated(EnumType.STRING)
    @Column(length = 20, nullable = false)
    private Requester requesterType;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "requested_by", nullable = false)
    private Users requestedBy;

    @Column(length = 200, nullable = false)
    private String reason;

    @Column(nullable = false)
    private Long amount;

    @Column(length = 200, nullable = false)
    private String paymentKey;

    @Enumerated(EnumType.STRING)
    @Column(length = 20, nullable = false)
    private Status status;

    @Column(length = 36, nullable = false)
    private String claimToken;

    @Column(nullable = false)
    private LocalDateTime leaseUntil;

    @Column(length = 64, nullable = false)
    private String idempotencyKey;

    @Column(nullable = false)
    private Integer attempts;

    @Column(length = 40)
    private String pgStatus;

    @Column(length = 400)
    private String pgSummary;

    public enum Requester {CUSTOMER, ADMIN}

    public enum Status {REQUESTED, PROCESSING, SUCCEEDED, FAILED, REVIEW}
}
