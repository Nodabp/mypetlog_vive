package com.mypetlog.entity.system;


import com.mypetlog.entity.base.BaseEntity;
import com.mypetlog.entity.user.Users;
import lombok.*;
import jakarta.persistence.*;

@Entity
@Table(name = "notifications")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Notification extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private Users users;

    @Column(length = 30, nullable = false)
    private String channel; // "APP","EMAIL","SMS","WEB"

    @Column(length = 100, nullable = false)
    private String type;    // "RESERVATION_CONFIRMED" 등

    @Column(length = 150, nullable = false)
    private String title;

    @Column(length = 1000)
    private String message;

    @Column(length = 255)
    private String linkUrl;

    @Column(nullable = true)
    private Boolean readFlag;

    @Column(nullable = true)
    private java.time.LocalDateTime readAt;
}
