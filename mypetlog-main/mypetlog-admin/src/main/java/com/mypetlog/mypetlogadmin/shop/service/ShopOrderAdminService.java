package com.mypetlog.mypetlogadmin.shop.service;

import com.mypetlog.entity.embed.Money;
import com.mypetlog.entity.shop.ShopOrder;
import com.mypetlog.entity.shop.ShopPaymentCancellation;
import com.mypetlog.entity.shop.ShopPaymentLog;
import com.mypetlog.entity.shop.mapped.AdminActionLog;
import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogadmin.global.audit.AdminAuditService;
import com.mypetlog.mypetlogadmin.repository.shopRepository.*;
import com.mypetlog.mypetlogadmin.shop.dto.OrderViews;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.*;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Admin order view and fulfillment progress (design section 6, 6.1). Refunds are not done here:
 * they go through the API's cancellation ledger (S3 command queue).
 */
@Service
@RequiredArgsConstructor
@Transactional
public class ShopOrderAdminService {
    public static final int PAGE_SIZE = 20;
    static final String TABLE = "shop_orders";
    private static final Map<ShopOrder.Status, ShopOrder.Status> NEXT = Map.of(
            ShopOrder.Status.PAID, ShopOrder.Status.PACKING,
            ShopOrder.Status.PACKING, ShopOrder.Status.SHIPPED,
            ShopOrder.Status.SHIPPED, ShopOrder.Status.DELIVERED);
    private static final Set<ShopPaymentCancellation.Status> ACTIVE_CANCELLATION =
            EnumSet.of(ShopPaymentCancellation.Status.REQUESTED, ShopPaymentCancellation.Status.PROCESSING, ShopPaymentCancellation.Status.REVIEW);
    private static final Set<String> APPROVAL_OPEN = Set.of("APPROVAL_PENDING", "APPROVAL_RECONCILING", "APPROVAL_REVIEW");
    private static final Pattern TRACKING = Pattern.compile("[A-Za-z0-9-]{4,60}");
    private static final Pattern PROVIDER_ID = Pattern.compile("(?:mypetlog\\d+_)?(\\d{1,18})");

    private final ShopOrderAdminRepository orders;
    private final ShopOrderItemAdminRepository items;
    private final ShopPaymentAdminRepository payments;
    private final ShopCancellationAdminRepository cancellations;
    private final ShopStockHistoryAdminRepository stockHistory;
    private final AdminAuditService audit;
    private final EntityManager em;

    public record Filter(ShopOrder.Status status, LocalDate from, LocalDate to, String orderId, String receiverName) {}

    @Transactional(readOnly = true)
    public Page<OrderViews.Row> list(Filter filter, int page) {
        Specification<ShopOrder> spec = (root, q, cb) -> cb.isNull(root.get("deletedAt"));
        if (filter.status() != null) spec = spec.and((root, q, cb) -> cb.equal(root.get("status"), filter.status()));
        if (filter.from() != null) spec = spec.and((root, q, cb) -> cb.greaterThanOrEqualTo(root.get("createdAt"), filter.from().atStartOfDay()));
        if (filter.to() != null) spec = spec.and((root, q, cb) -> cb.lessThan(root.get("createdAt"), filter.to().plusDays(1).atStartOfDay()));
        if (StringUtils.hasText(filter.orderId())) {
            var matcher = PROVIDER_ID.matcher(filter.orderId().trim());
            long id = matcher.matches() ? Long.parseLong(matcher.group(1)) : -1;
            spec = spec.and((root, q, cb) -> cb.equal(root.get("id"), id));
        }
        if (StringUtils.hasText(filter.receiverName())) {
            String name = filter.receiverName().trim();
            spec = spec.and((root, q, cb) -> cb.equal(root.get("receiverName"), name));
        }
        var result = orders.findAll(spec, PageRequest.of(Math.max(page, 0), PAGE_SIZE, Sort.by(Sort.Order.desc("id"))));
        var ids = result.getContent().stream().map(ShopOrder::getId).toList();
        var cancelByOrder = ids.isEmpty() ? Map.<Long, ShopPaymentCancellation>of()
                : cancellations.findByOrderIdIn(ids).stream().collect(Collectors.toMap(c -> c.getOrder().getId(), Function.identity()));
        return result.map(o -> new OrderViews.Row(o.getId(), o.getCreatedAt(), o.getUsers().getNickname(), o.getReceiverName(),
                o.getStatus(), amount(o.getTotalAmount()), paymentState(o),
                Optional.ofNullable(cancelByOrder.get(o.getId())).map(c -> c.getStatus().name()).orElse(null)));
    }

    @Transactional(readOnly = true)
    public OrderViews.Detail detail(Long id) {
        var order = orders.findById(id).filter(o -> o.getDeletedAt() == null)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "주문을 찾을 수 없습니다."));
        var optionNames = items.findOptionsByOrderId(id).stream().collect(Collectors.groupingBy(o -> o.getOrderItem().getId(),
                Collectors.mapping(o -> o.getNameSnapshot(), Collectors.joining(", "))));
        var itemViews = items.findWithProductByOrderId(id).stream().map(i -> new OrderViews.Item(i.getProduct().getName(), i.getQuantity(),
                amount(i.getUnitPrice()), optionNames.get(i.getId()))).toList();
        var paymentViews = payments.findByOrderIdOrderByIdAsc(id).stream()
                .map(p -> new OrderViews.Payment(p.getCreatedAt(), p.getMethod(), p.getStatus())).toList();
        var cancellation = cancellations.findByOrderId(id).map(c -> new OrderViews.Cancellation(c.getStatus().name(), c.getRequesterType().name(),
                c.getReason(), c.getAmount(), c.getAttempts(), c.getPgStatus(), c.getLeaseUntil(), c.getUpdatedAt())).orElse(null);
        var reasons = List.of("HOLD_" + id, "ORDER_" + id, "RELEASED_" + id, "RELEASE_" + id);
        var stock = stockHistory.findByReasonInOrderByIdAsc(reasons).stream()
                .map(h -> new OrderViews.Stock(h.getCreatedAt(), h.getProduct().getName(), h.getChangeQty(), h.getReason())).toList();
        var address = order.getShippingAddress() == null ? null : String.join(" ", Arrays.stream(new String[]{
                order.getShippingAddress().getZipCode(), order.getShippingAddress().getState(), order.getShippingAddress().getCity(),
                order.getShippingAddress().getStreet()}).filter(StringUtils::hasText).toList());
        var next = NEXT.get(order.getStatus());
        String blocked = next == null ? null : blockedReason(order, cancellations.findByOrderId(id).orElse(null));
        return new OrderViews.Detail(order.getId(), order.getCreatedAt(), order.getStatus(), order.getUsers().getNickname(),
                order.getReceiverName(), order.getReceiverPhone(), address, order.getDeliveryMemo(),
                amount(order.getTotalAmount()), amount(order.getDiscountAmount()), order.getUsedPoint() == null ? 0 : order.getUsedPoint(),
                order.getCouponIssue() == null ? null : order.getCouponIssue().getCoupon().getName(),
                order.getCourier(), order.getTrackingNumber(), order.getShippedAt(), order.getDeliveredAt(),
                itemViews, paymentViews, cancellation, stock, next, blocked, refundable(order, cancellation), reconcileKind(order, cancellation));
    }

    /** Admin refund is offered for CREATED/PAID/PACKING orders without a cancellation record (or after a provider refusal). */
    private static boolean refundable(ShopOrder order, OrderViews.Cancellation cancellation) {
        var status = order.getStatus();
        return (status == ShopOrder.Status.CREATED || status == ShopOrder.Status.PAID || status == ShopOrder.Status.PACKING)
                && (cancellation == null || "FAILED".equals(cancellation.status()));
    }

    /** CANCELLATION or PAYMENT when "조회 후 반영" applies, else null. */
    private String reconcileKind(ShopOrder order, OrderViews.Cancellation cancellation) {
        if (cancellation != null && ("REVIEW".equals(cancellation.status()) || "PROCESSING".equals(cancellation.status()))) return "CANCELLATION";
        return paymentState(order) != null ? "PAYMENT" : null;
    }

    /**
     * Moves the order one step forward (PAID -> PACKING -> SHIPPED -> DELIVERED). The order row lock is the same
     * one the API cancellation takes first, so a concurrent customer cancellation and this change serialize:
     * whichever commits first wins and the other sees the new state.
     */
    public ShopOrder.Status advance(Long id, ShopOrder.Status expected, String courier, String trackingNumber, Users admin) {
        var order = orders.findForUpdate(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "주문을 찾을 수 없습니다."));
        em.refresh(order, LockModeType.PESSIMISTIC_WRITE);
        if (expected == null || order.getStatus() != expected)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "주문 상태가 바뀌었습니다. 현재 상태: " + order.getStatus() + ". 화면을 새로 고쳐 주세요.");
        var next = NEXT.get(order.getStatus());
        if (next == null) throw new ResponseStatusException(HttpStatus.CONFLICT, order.getStatus() + " 상태에서는 진행할 수 없습니다.");
        var blocked = blockedReason(order, cancellations.findForUpdateByOrderId(id).orElse(null));
        if (blocked != null) throw new ResponseStatusException(HttpStatus.CONFLICT, blocked);
        var now = java.time.LocalDateTime.now();
        String detail = "";
        if (next == ShopOrder.Status.SHIPPED) {
            String c = courier == null ? "" : courier.trim();
            String t = trackingNumber == null ? "" : trackingNumber.trim();
            if (c.isEmpty() || c.length() > 40 || !TRACKING.matcher(t).matches())
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "택배사(1~40자)와 송장번호(영문·숫자·하이픈 4~60자)를 입력해 주세요.");
            order.setCourier(c);
            order.setTrackingNumber(t);
            order.setShippedAt(now);
            detail = ", " + c + " " + t;
        } else if (next == ShopOrder.Status.DELIVERED) {
            order.setDeliveredAt(now);
        }
        order.setStatus(next);
        audit.record(admin, AdminActionLog.ActionType.UPDATE, TABLE, id, "배송 상태: " + expected + " -> " + next + detail);
        return next;
    }

    private String blockedReason(ShopOrder order, ShopPaymentCancellation cancellation) {
        if (cancellation != null && ACTIVE_CANCELLATION.contains(cancellation.getStatus()))
            return "취소가 진행 중이거나 확인이 필요한 주문입니다(" + cancellation.getStatus() + "). 취소 결과를 먼저 정리해 주세요.";
        if (order.getStatus() == ShopOrder.Status.PAID) {
            var latest = payments.findTopByOrderIdOrderByIdDesc(order.getId()).map(ShopPaymentLog::getStatus).orElse(null);
            if (!"PAID".equals(latest)) return "결제 기록이 결제 완료 상태가 아닙니다(" + latest + "). 결제 확인 후 진행해 주세요.";
        }
        return null;
    }

    private String paymentState(ShopOrder order) {
        if (order.getStatus() != ShopOrder.Status.CREATED) return null;
        return payments.findTopByOrderIdOrderByIdDesc(order.getId()).map(ShopPaymentLog::getStatus)
                .filter(APPROVAL_OPEN::contains).orElse(null);
    }

    private static long amount(Money money) {return money == null || money.getAmount() == null ? 0 : money.getAmount().longValue();}
}
