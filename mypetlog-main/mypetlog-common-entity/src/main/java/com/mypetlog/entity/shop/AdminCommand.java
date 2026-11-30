package com.mypetlog.entity.shop;

import com.mypetlog.entity.base.BaseEntity;
import com.mypetlog.entity.user.Users;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Admin app -> API command queue row (design section 3.3, 5). The admin app only inserts QUEUED rows; the API
 * processor claims them with FOR UPDATE SKIP LOCKED, performs any provider call and records the result here.
 * (type, targetId, requestKey) is unique so a double click creates one command.
 */
@Entity
@Table(name = "admin_commands")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminCommand extends BaseEntity {
    public static final int MAX_ATTEMPTS = 5;

    @Enumerated(EnumType.STRING)
    @Column(length = 40, nullable = false)
    private Type type;

    @Column(nullable = false)
    private Long targetId;

    /** JSON, at most 2000 characters (refund reason, statistics period, ...). */
    @Column(length = 2000)
    private String payload;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "requested_by", nullable = false)
    private Users requestedBy;

    @Column(length = 64, nullable = false)
    private String requestKey;

    @Enumerated(EnumType.STRING)
    @Column(length = 20, nullable = false)
    private Status status;

    @Column(length = 36)
    private String claimToken;

    /** RUNNING: lease end. QUEUED after a transient failure: earliest time of the next attempt. */
    private LocalDateTime leaseUntil;

    @Column(nullable = false)
    private Integer attempts;

    @Column(length = 60)
    private String resultCode;

    @Column(length = 400)
    private String resultMessage;

    private LocalDateTime finishedAt;

    public enum Type {ORDER_REFUND, PAYMENT_RECONCILE, CANCELLATION_RECONCILE, STATS_RUN}

    public enum Status {QUEUED, RUNNING, DONE, FAILED}
}
