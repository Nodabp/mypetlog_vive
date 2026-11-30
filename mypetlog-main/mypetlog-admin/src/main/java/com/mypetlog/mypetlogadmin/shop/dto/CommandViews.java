package com.mypetlog.mypetlogadmin.shop.dto;

import com.mypetlog.entity.shop.AdminCommand;

import java.time.LocalDateTime;

/** Read models for the admin command and payment-issue screens. */
public final class CommandViews {
    private CommandViews() {}

    public record Row(Long id, AdminCommand.Type type, Long targetId, AdminCommand.Status status, int attempts, String requester,
                      String resultCode, String resultMessage, LocalDateTime createdAt, LocalDateTime finishedAt) {}

    /** kind: PAYMENT (approval ledger) or CANCELLATION (cancellation ledger); both reconcile with the provider lookup. */
    public record Issue(Long orderId, String kind, String status, String note, LocalDateTime since, boolean commandActive) {}
}
