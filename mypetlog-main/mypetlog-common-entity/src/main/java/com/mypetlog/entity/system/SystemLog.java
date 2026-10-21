package com.mypetlog.entity.system;

import com.mypetlog.entity.base.BaseEntity;
import com.mypetlog.entity.user.Users;
import lombok.*;
import jakarta.persistence.*;

@Entity
@Table(name = "logs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SystemLog extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private Users users;

    @Column(length = 30, nullable = false)
    private String level;   // "INFO","WARN","ERROR","AUDIT"

    @Column(length = 100, nullable = false)
    private String category; // "RESERVATION","PAYMENT","AOP"

    @Column(length = 1000, nullable = false)
    private String message;

    @Column(length = 100)
    private String clientIp;

    @Column(length = 200)
    private String userAgent;

    @Column(length = 255)
    private String traceId; // 분산추적 / WS / Node 연동 식별자
}