package com.mypetlog.entity.shared;


import com.mypetlog.entity.base.BaseEntity;
import com.mypetlog.entity.user.Users;
import lombok.*;
import jakarta.persistence.*;

@Entity
@Table(name = "favorites",
        uniqueConstraints = @UniqueConstraint(name = "uq_fav_user_target", columnNames = {"user_id", "targetType", "targetId"})
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Favorite extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private Users users;

    @Column(length = 40, nullable = false)
    private String targetType; // "VENDOR","SERVICE","BOARD","SHOP_PRODUCT","MARKET_PRODUCT"

    @Column(nullable = false)
    private Long targetId;
}
