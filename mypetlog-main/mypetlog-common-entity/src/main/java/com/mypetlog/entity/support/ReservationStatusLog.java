package com.mypetlog.entity.support;

import com.mypetlog.entity.base.BaseEntity;
import com.mypetlog.entity.user.Users;
import lombok.*;
import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "reservation_status_logs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReservationStatusLog extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reservation_id", nullable = false)
    private Reservation reservation;

    @Enumerated(EnumType.STRING)
    @Column(length = 20, nullable = false)
    private Reservation.Status fromStatus;

    @Enumerated(EnumType.STRING)
    @Column(length = 20, nullable = false)
    private Reservation.Status toStatus;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "actor_id")
    private Users actor; // 변경 수행자

    @Column(nullable = false)
    private LocalDateTime changedAt;

    @Column(length = 400)
    private String reason;
}
