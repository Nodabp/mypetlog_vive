package com.mypetlog.mypetlogapi.shop.service;

import com.mypetlog.common.core.error.CustomException;
import com.mypetlog.common.core.error.ErrorCode;
import com.mypetlog.entity.shop.ShopOrder;
import com.mypetlog.entity.shop.ShopOrderItem;
import com.mypetlog.entity.shop.ShopPaymentLog;
import com.mypetlog.entity.shop.ShopProduct;
import com.mypetlog.entity.shop.mapped.ShopStockHistory;
import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogapi.repository.shopRepository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class TossConfirmService {

    private final ShopOrderAPIRepository shopOrderRepository;
    private final ShopPaymentLogRepository paymentLogRepository;
    private final ShopOrderItemAPIRepository orderItemRepository;
    private final ShopPointService pointService;
    private final ShopUserCouponService couponService;
    private final ShopStockHistoryAPIRepository stockHistoryRepository;
    private final ShopProductAPIRepository productRepository;

    @Transactional
    public boolean confirmPayment(String paymentKey, Long orderId) {
        log.info("confirmPayment called: paymentKey={}, orderId={}", paymentKey, orderId);

        ShopOrder order = shopOrderRepository.findById(orderId)
                .orElseThrow(() -> new CustomException(ErrorCode.NOT_FOUND));

        ShopPaymentLog paymentLog = paymentLogRepository.findTopByOrderIdOrderByCreatedAtDesc(orderId)
                .orElseThrow(() -> new CustomException(ErrorCode.PAYMENT_FAIL));

        if (!paymentKey.equals(paymentLog.getPgTransactionId())) {
            log.warn("결제키 불일치: 요청={} 저장={}", paymentKey, paymentLog.getPgTransactionId());
            order.setStatus(ShopOrder.Status.CANCELED);
            shopOrderRepository.save(order);
            return false;
        }

        Users user = order.getUsers();

        if (!ShopOrder.Status.PAID.equals(order.getStatus())) {
            if (user != null) {
                Long usedPoint = order.getUsedPoint() != null ? order.getUsedPoint() : 0L;
                pointService.cancelPoint(user.getId(), usedPoint, "결제 실패 환불", order);
            }
            if (order.getCouponIssue() != null) {
                couponService.rollbackCoupon(order.getCouponIssue().getId());
            }
            order.setStatus(ShopOrder.Status.CANCELED);
            shopOrderRepository.save(order);
            return false;
        }

        // 주문 상품 재고 검증
        List<ShopOrderItem> items = orderItemRepository.findByOrderId(orderId);
        for (ShopOrderItem item : items) {
            ShopProduct product = item.getProduct();
            if (product.getStock() < item.getQuantity()) {
                // 재고 부족 → 결제 취소 처리
                if (user != null) {
                    Long usedPoint = order.getUsedPoint() != null ? order.getUsedPoint() : 0L;
                    pointService.cancelPoint(user.getId(), usedPoint, "재고 부족 환불", order);
                }
                if (order.getCouponIssue() != null) {
                    couponService.rollbackCoupon(order.getCouponIssue().getId());
                }
                order.setStatus(ShopOrder.Status.CANCELED);
                shopOrderRepository.save(order);
                return false;
            }
        }

        // 재고 차감 & 재고 히스토리 기록
        for (ShopOrderItem item : items) {
            ShopProduct product = item.getProduct();
            product.setStock(product.getStock() - item.getQuantity());
            productRepository.save(product);

            stockHistoryRepository.save(ShopStockHistory.builder()
                    .product(product)
                    .changeQty(-item.getQuantity())
                    .reason("ORDER")
                    .changedBy(user)
                    .build());
        }

        // 포인트 적립
        if (user != null) {
            int rewardPoints = calculateRewardPoints(order);
            pointService.earnPoint(user.getId(), (long) rewardPoints, "결제 포인트 적립", order);
        }

        order.setStatus(ShopOrder.Status.PAID);
        shopOrderRepository.save(order);

        return true;
    }


    private int calculateRewardPoints(ShopOrder order) {
        BigDecimal rate = new BigDecimal("0.05"); // 5% 적립
        return rate.multiply(order.getTotalAmount().getAmount()).intValue();
    }
}
