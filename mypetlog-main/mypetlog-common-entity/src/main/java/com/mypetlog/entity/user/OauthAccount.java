package com.mypetlog.entity.user;

import com.mypetlog.entity.base.BaseEntity;
import lombok.*;
import jakarta.persistence.*;

@Entity
@Table(name = "oauth_accounts",
        uniqueConstraints = @UniqueConstraint(name = "uq_oauth_provider_user", columnNames = {"provider", "providerUserId"})
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OauthAccount extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private Users users;

    @Column(length = 30, nullable = false)
    private String provider;       // "google","kakao"

    @Column(length = 180, nullable = false)
    private String providerUserId;

    @Column(length = 200, nullable = true)
    private String emailFromProvider;

    @Column(length = 500, nullable = true)
    private String avatarUrl;

    @Column(length = 500)
    private String refreshTokenHint; // 토큰 해시/마커 등(옵션)
}
