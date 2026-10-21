package com.mypetlog.entity.shop.point;

import com.mypetlog.entity.base.BaseEntity;
import com.mypetlog.entity.user.Users;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "shop_points")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ShopPoint extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private Users user;

    @Column(nullable = false)
    private Long balance; // 현재 보유 포인트
}

