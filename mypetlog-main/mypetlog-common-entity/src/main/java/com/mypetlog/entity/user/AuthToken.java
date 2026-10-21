package com.mypetlog.entity.user;

import com.mypetlog.entity.base.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "auth_tokens",
        uniqueConstraints = @UniqueConstraint(name = "uq_user_provider", columnNames = {"user_id", "provider"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuthToken extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private Users users;

    @Column(length = 30, nullable = false)
    private String provider;  // "google", "kakao", "internal"

    @Column(length = 500)
    private String accessToken;

    @Column(length = 500)
    private String refreshToken;

    @Column
    private LocalDateTime accessTokenExpiry;

    @Column
    private LocalDateTime refreshTokenExpiry;

    @Column(length = 200)
    private String tokenScope;  // optional: "openid profile email"

    @Column
    private Boolean revoked;  // 탈취/로그아웃 시 true
}
