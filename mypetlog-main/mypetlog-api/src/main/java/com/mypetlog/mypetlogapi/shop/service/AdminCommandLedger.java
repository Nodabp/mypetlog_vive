package com.mypetlog.mypetlogapi.shop.service;

import com.mypetlog.entity.shop.AdminCommand;
import com.mypetlog.mypetlogapi.repository.shopRepository.AdminCommandRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Database steps of the admin command queue (design section 5). Each public method is one short transaction. */
@Service
@RequiredArgsConstructor
@Transactional(isolation = Isolation.READ_COMMITTED)
public class AdminCommandLedger {
    static final long LEASE_SECONDS = 180;
    static final long RETRY_BASE_SECONDS = 10;
    static final int BATCH = 10;

    private final AdminCommandRepository commands;
    private final Clock paymentClock;

    /** What the executor needs. The claim token proves this processor still owns the row when it reports back. */
    public record Claimed(Long id, AdminCommand.Type type, Long targetId, String payload, Long requestedBy, String claim, int attempts) {}

    /** Claims due commands and commits, so the row locks are released before any provider call. */
    public List<Claimed> claim() {
        var claimed = new ArrayList<Claimed>();
        for (var command : commands.lockDue(now(), BATCH)) {
            if (command.getAttempts() >= AdminCommand.MAX_ATTEMPTS) {
                // A crashed processor used up the last attempt; do not run it again.
                finish(command, AdminCommand.Status.FAILED, "ATTEMPTS_EXHAUSTED", "처리 시도 횟수(" + AdminCommand.MAX_ATTEMPTS + "회)를 넘겼습니다.");
                continue;
            }
            command.setStatus(AdminCommand.Status.RUNNING);
            command.setClaimToken(UUID.randomUUID().toString());
            command.setLeaseUntil(now().plusSeconds(LEASE_SECONDS));
            command.setAttempts(command.getAttempts() + 1);
            claimed.add(new Claimed(command.getId(), command.getType(), command.getTargetId(), command.getPayload(),
                    command.getRequestedBy().getId(), command.getClaimToken(), command.getAttempts()));
        }
        commands.flush();
        return claimed;
    }

    public void done(Claimed claim, String message) {
        owned(claim).ifPresent(command -> finish(command, AdminCommand.Status.DONE, "OK", message));
    }

    /** A business error (state mismatch, provider refusal): recorded as FAILED, never retried. */
    public void fail(Claimed claim, String code, String message) {
        owned(claim).ifPresent(command -> finish(command, AdminCommand.Status.FAILED, code, message));
    }

    /** A transient error: retry after a backoff, or FAILED once the attempts are used up. */
    public void retryLater(Claimed claim, String code, String message) {
        owned(claim).ifPresent(command -> {
            if (command.getAttempts() >= AdminCommand.MAX_ATTEMPTS) {
                finish(command, AdminCommand.Status.FAILED, "RETRY_EXHAUSTED", code + ": " + message);
                return;
            }
            command.setStatus(AdminCommand.Status.QUEUED);
            command.setClaimToken(null);
            command.setLeaseUntil(now().plusSeconds(RETRY_BASE_SECONDS * command.getAttempts()));
            command.setResultCode(code);
            command.setResultMessage(clip(message));
        });
    }

    private Optional<AdminCommand> owned(Claimed claim) {
        return commands.findById(claim.id())
                .filter(c -> c.getStatus() == AdminCommand.Status.RUNNING && claim.claim().equals(c.getClaimToken()));
    }

    private void finish(AdminCommand command, AdminCommand.Status status, String code, String message) {
        command.setStatus(status);
        command.setClaimToken(null);
        command.setLeaseUntil(null);
        command.setResultCode(code);
        command.setResultMessage(clip(message));
        command.setFinishedAt(now());
    }

    private static String clip(String value) {return value == null ? null : value.length() <= 400 ? value : value.substring(0, 400);}
    private LocalDateTime now() {return LocalDateTime.ofInstant(Instant.ofEpochMilli(paymentClock.millis()), ZoneId.systemDefault());}
}
