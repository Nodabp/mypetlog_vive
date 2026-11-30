package com.mypetlog.mypetlogadmin.shop.service;

import com.mypetlog.entity.shop.AdminCommand;
import com.mypetlog.entity.shop.ShopOrder;
import com.mypetlog.entity.shop.ShopPaymentCancellation;
import com.mypetlog.entity.shop.mapped.AdminActionLog;
import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogadmin.global.audit.AdminAuditService;
import com.mypetlog.mypetlogadmin.repository.shopRepository.*;
import com.mypetlog.mypetlogadmin.shop.dto.CommandViews;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Creates admin commands for the API processor (design sections 3.3, 5, 6, 6.3). Money never moves here: the command
 * row and its audit log are written in one transaction and the API does the provider call. The API re-validates
 * everything, so the checks below only keep obviously wrong requests off the queue.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class ShopCommandAdminService {
    public static final int PAGE_SIZE = 30;
    static final String TABLE = "shop_orders";
    private static final Pattern REQUEST_KEY = Pattern.compile("[A-Za-z0-9-]{8,64}");
    private static final Pattern LEASE = Pattern.compile("\"e\"\\s*:\\s*(\\d+)");
    private static final Set<AdminCommand.Status> ACTIVE = EnumSet.of(AdminCommand.Status.QUEUED, AdminCommand.Status.RUNNING);
    private static final Set<ShopOrder.Status> REFUNDABLE = EnumSet.of(ShopOrder.Status.CREATED, ShopOrder.Status.PAID, ShopOrder.Status.PACKING);
    private static final Set<String> APPROVAL_LEASED = Set.of("APPROVAL_PENDING", "APPROVAL_RECONCILING");
    private static final List<String> APPROVAL_OPEN = List.of("APPROVAL_PENDING", "APPROVAL_RECONCILING", "APPROVAL_REVIEW");
    private static final Set<ShopPaymentCancellation.Status> CANCELLATION_OPEN =
            EnumSet.of(ShopPaymentCancellation.Status.PROCESSING, ShopPaymentCancellation.Status.REVIEW);

    private final AdminCommandAdminRepository commands;
    private final ShopOrderAdminRepository orders;
    private final ShopPaymentAdminRepository payments;
    private final ShopCancellationAdminRepository cancellations;
    private final AdminAuditService audit;

    /** @return the command; an existing one when the same (type, order, requestKey) was already requested (double click). */
    public AdminCommand request(AdminCommand.Type type, Long orderId, String requestKey, String reason, Users admin) {
        if (requestKey == null || !REQUEST_KEY.matcher(requestKey).matches())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "요청 번호가 올바르지 않습니다. 화면을 새로 고쳐 주세요.");
        var duplicate = commands.findByTypeAndTargetIdAndRequestKey(type, orderId, requestKey);
        if (duplicate.isPresent()) return duplicate.get();
        var order = orders.findById(orderId).filter(o -> o.getDeletedAt() == null)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "주문을 찾을 수 없습니다."));
        var cancellation = cancellations.findByOrderId(orderId).orElse(null);
        String payload = null;
        switch (type) {
            case ORDER_REFUND -> {
                if (!REFUNDABLE.contains(order.getStatus()))
                    throw conflict("환불은 CREATED·PAID·PACKING 주문에서만 요청할 수 있습니다(현재 " + order.getStatus() + ").");
                if (cancellation != null && cancellation.getStatus() != ShopPaymentCancellation.Status.FAILED)
                    throw conflict("이미 취소 기록이 있습니다(" + cancellation.getStatus() + "). 진행 중이거나 확인이 필요하면 '조회 후 반영'을 사용해 주세요.");
                String cleaned = reason == null ? "" : reason.trim();
                if (cleaned.isEmpty() || cleaned.length() > 200)
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "환불 사유(1~200자)를 입력해 주세요.");
                payload = "{\"reason\":" + quote(cleaned) + "}";
            }
            case PAYMENT_RECONCILE -> {
                var latest = payments.findTopByOrderIdOrderByIdDesc(orderId).map(l -> l.getStatus()).orElse(null);
                if (order.getStatus() != ShopOrder.Status.CREATED || latest == null || !APPROVAL_OPEN.contains(latest))
                    throw conflict("결제 확인이 필요한 주문이 아닙니다.");
            }
            case CANCELLATION_RECONCILE -> {
                if (cancellation == null || !CANCELLATION_OPEN.contains(cancellation.getStatus()))
                    throw conflict("확인할 취소 기록이 없습니다.");
            }
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "지원하지 않는 명령입니다.");
        }
        if (commands.existsByTypeAndTargetIdAndStatusIn(type, orderId, ACTIVE))
            throw conflict("같은 요청이 이미 처리 대기 중입니다. 명령 목록에서 결과를 확인해 주세요.");
        var saved = commands.save(AdminCommand.builder().type(type).targetId(orderId).payload(payload).requestedBy(admin)
                .requestKey(requestKey).status(AdminCommand.Status.QUEUED).attempts(0).build());
        // Same transaction as the command: no log means no command. The reason text is admin-entered, not personal data.
        audit.record(admin, AdminActionLog.ActionType.CREATE, TABLE, orderId, "명령 요청: " + type + " (#" + saved.getId() + ")");
        return saved;
    }

    @Transactional(readOnly = true)
    public Page<CommandViews.Row> list(int page) {
        return commands.findAllByOrderByIdDesc(PageRequest.of(Math.max(page, 0), PAGE_SIZE)).map(ShopCommandAdminService::row);
    }

    @Transactional(readOnly = true)
    public List<CommandViews.Row> forOrder(Long orderId) {
        return commands.findTop10ByTargetIdAndTypeInOrderByIdDesc(orderId,
                List.of(AdminCommand.Type.ORDER_REFUND, AdminCommand.Type.PAYMENT_RECONCILE, AdminCommand.Type.CANCELLATION_RECONCILE))
                .stream().map(ShopCommandAdminService::row).toList();
    }

    /** Orders whose provider state must be checked by hand (design 6.3). Nothing is processed automatically. */
    @Transactional(readOnly = true)
    public List<CommandViews.Issue> paymentIssues() {
        var now = System.currentTimeMillis();
        var issues = new ArrayList<CommandViews.Issue>();
        for (var log : payments.findUnsettledApprovals(APPROVAL_OPEN, PageRequest.of(0, 200))) {
            boolean review = "APPROVAL_REVIEW".equals(log.getStatus());
            if (!review && APPROVAL_LEASED.contains(log.getStatus())) {
                Matcher lease = LEASE.matcher(log.getRawPayload() == null ? "" : log.getRawPayload());
                if (!lease.find() || Long.parseLong(lease.group(1)) > now) continue; // still being processed by the API
            }
            Long orderId = log.getOrder().getId();
            issues.add(new CommandViews.Issue(orderId, "PAYMENT", log.getStatus(), review ? "결과 확인 필요" : "처리 시간 초과",
                    log.getCreatedAt(), commands.existsByTypeAndTargetIdAndStatusIn(AdminCommand.Type.PAYMENT_RECONCILE, orderId, ACTIVE)));
        }
        var nowTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(now), ZoneId.systemDefault());
        for (var row : cancellations.findTop200ByStatusInOrderByIdDesc(CANCELLATION_OPEN)) {
            boolean review = row.getStatus() == ShopPaymentCancellation.Status.REVIEW;
            if (!review && row.getLeaseUntil().isAfter(nowTime)) continue;
            Long orderId = row.getOrder().getId();
            issues.add(new CommandViews.Issue(orderId, "CANCELLATION", row.getStatus().name(), review ? "결과 확인 필요" : "처리 시간 초과",
                    row.getUpdatedAt(), commands.existsByTypeAndTargetIdAndStatusIn(AdminCommand.Type.CANCELLATION_RECONCILE, orderId, ACTIVE)));
        }
        return issues;
    }

    private static CommandViews.Row row(AdminCommand c) {
        return new CommandViews.Row(c.getId(), c.getType(), c.getTargetId(), c.getStatus(), c.getAttempts(),
                c.getRequestedBy() == null ? "-" : c.getRequestedBy().getNickname(), c.getResultCode(), c.getResultMessage(),
                c.getCreatedAt(), c.getFinishedAt());
    }

    private static ResponseStatusException conflict(String message) {return new ResponseStatusException(HttpStatus.CONFLICT, message);}

    private static String quote(String text) {
        var builder = new StringBuilder("\"");
        for (char ch : text.toCharArray()) {
            if (ch == '"' || ch == '\\') builder.append('\\').append(ch);
            else if (ch < 0x20) builder.append(' ');
            else builder.append(ch);
        }
        return builder.append('"').toString();
    }
}
