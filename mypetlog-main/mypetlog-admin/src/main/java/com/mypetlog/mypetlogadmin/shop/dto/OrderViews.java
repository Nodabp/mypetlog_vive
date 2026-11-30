package com.mypetlog.mypetlogadmin.shop.dto;

import com.mypetlog.entity.shop.ShopOrder;

import java.time.LocalDateTime;
import java.util.List;

/** Read models for the admin order screens. Payment logs expose status and time only, never raw payloads. */
public final class OrderViews {
    private OrderViews() {}

    public record Row(Long id, LocalDateTime createdAt, String buyer, String receiverName, ShopOrder.Status status, long total,
                      String paymentState, String cancellationState) {}

    public record Item(String productName, int quantity, long unitPrice, String options) {}

    public record Payment(LocalDateTime at, String method, String status) {}

    public record Cancellation(String status, String requester, String reason, long amount, int attempts, String pgStatus,
                               LocalDateTime leaseUntil, LocalDateTime updatedAt) {}

    public record Stock(LocalDateTime at, String product, int change, String reason) {}

    public record Detail(Long id, LocalDateTime createdAt, ShopOrder.Status status, String buyer,
                         String receiverName, String receiverPhone, String address, String deliveryMemo,
                         long total, long discount, long usedPoint, String couponName,
                         String courier, String trackingNumber, LocalDateTime shippedAt, LocalDateTime deliveredAt,
                         List<Item> items, List<Payment> payments, Cancellation cancellation, List<Stock> stock,
                         ShopOrder.Status nextStatus, String blockedReason, boolean refundable, String reconcileKind) {
        public boolean needsTracking() {return nextStatus == ShopOrder.Status.SHIPPED;}
    }
}
