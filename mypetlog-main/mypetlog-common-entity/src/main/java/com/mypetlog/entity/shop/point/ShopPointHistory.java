package com.mypetlog.entity.shop.point;

import com.mypetlog.entity.base.BaseEntity;
import com.mypetlog.entity.shop.ShopOrder;
import com.mypetlog.entity.user.Users;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "shop_point_history")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ShopPointHistory extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private Users user;

    @Enumerated(EnumType.STRING)
    @Column(length = 20, nullable = false)
    private Type type; // EARN, USE, EXPIRE

    @Column(nullable = false)
    private Long amount;

    @Column(length = 255)
    private String description; // 예: "주문 적립", "주문 사용", "이벤트 지급"

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id")
    private ShopOrder order; // 주문 연계 가능

    public enum Type {EARN, USE, EXPIRE}
}

