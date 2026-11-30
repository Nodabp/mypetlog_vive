package com.mypetlog.mypetlogapi.shop.service;

import com.mypetlog.common.core.error.CustomException;
import com.mypetlog.common.core.error.ErrorCode;
import com.mypetlog.entity.shop.ShopPaymentCancellation;
import com.mypetlog.mypetlogapi.repository.shopRepository.ShopPaymentCancellationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.minidev.json.JSONObject;
import net.minidev.json.parser.JSONParser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.EnumSet;
import java.util.Set;

/**
 * Runs admin commands (design section 5). Deliberately not transactional: claiming and reporting are short
 * {@link AdminCommandLedger} transactions and the provider calls inside the executors run outside any transaction.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminCommandProcessor {
    static final String DEFAULT_REASON = "관리자 환불";
    /** Errors that may clear up by themselves (provider outage, result still being confirmed, lease held by another). */
    private static final Set<ErrorCode> TRANSIENT = EnumSet.of(ErrorCode.CANCELLATION_REVIEW_REQUIRED, ErrorCode.PAYMENT_REVIEW_REQUIRED,
            ErrorCode.PAYMENT_PROVIDER_UNAVAILABLE, ErrorCode.REFUND_PROCESSING, ErrorCode.PAYMENT_PROCESSING);
    private static final Set<ShopPaymentCancellation.Status> RECONCILABLE =
            EnumSet.of(ShopPaymentCancellation.Status.REVIEW, ShopPaymentCancellation.Status.PROCESSING);

    private final AdminCommandLedger ledger;
    private final ShopOrderCancellationService cancellation;
    private final TossConfirmService approval;
    private final ShopPaymentCancellationRepository cancellations;
    @Value("${mypetlog.admin-commands.enabled:true}")
    private boolean enabled;

    @Scheduled(fixedDelayString = "${mypetlog.admin-commands.poll-ms:2000}", initialDelayString = "${mypetlog.admin-commands.poll-ms:2000}")
    public void poll() {
        if (!enabled) return;
        try {
            processOnce();
        } catch (RuntimeException exception) {
            log.warn("Admin command poll failed: {}", exception.getClass().getSimpleName());
        }
    }

    /** One claim-and-run round. Returns how many commands this caller ran. */
    public int processOnce() {
        var claimed = ledger.claim();
        for (var command : claimed) run(command);
        return claimed.size();
    }

    private void run(AdminCommandLedger.Claimed command) {
        try {
            execute(command);
            ledger.done(command, null);
        } catch (CustomException exception) {
            var code = exception.getErrorCode();
            if (TRANSIENT.contains(code)) ledger.retryLater(command, code.name(), exception.getMessage());
            else ledger.fail(command, code.name(), exception.getMessage());
        } catch (RuntimeException exception) {
            log.warn("Admin command attempt failed. commandId={}, type={}, attempt={}, error={}",
                    command.id(), command.type(), command.attempts(), exception.getClass().getSimpleName());
            ledger.retryLater(command, "UNEXPECTED_ERROR", exception.getClass().getSimpleName());
        }
    }

    private void execute(AdminCommandLedger.Claimed command) {
        switch (command.type()) {
            case ORDER_REFUND -> refund(command);
            case PAYMENT_RECONCILE -> approval.reconcile(command.targetId());
            case CANCELLATION_RECONCILE -> cancellation.reconcile(command.targetId());
            default -> throw new CustomException(ErrorCode.INVALID_INPUT);
        }
    }

    /**
     * A retry of a refund whose ledger row is already in flight (REVIEW or expired PROCESSING) reconciles with the
     * provider lookup instead of starting a second cancellation. A FAILED row is reopened by the ledger for admins.
     */
    private void refund(AdminCommandLedger.Claimed command) {
        var existing = cancellations.findByOrderId(command.targetId());
        if (existing.isPresent() && RECONCILABLE.contains(existing.get().getStatus())) {
            cancellation.reconcile(command.targetId());
            return;
        }
        cancellation.cancel(command.targetId(), ShopPaymentCancellation.Requester.ADMIN, command.requestedBy(), reason(command.payload()));
    }

    static String reason(String payload) {
        if (payload == null || payload.isBlank()) return DEFAULT_REASON;
        try {
            var value = ((JSONObject) new JSONParser(JSONParser.MODE_PERMISSIVE).parse(payload)).get("reason");
            return value == null || value.toString().isBlank() ? DEFAULT_REASON : value.toString().trim();
        } catch (Exception exception) {
            return DEFAULT_REASON;
        }
    }
}
