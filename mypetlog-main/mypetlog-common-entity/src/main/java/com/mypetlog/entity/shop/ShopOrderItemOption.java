package com.mypetlog.entity.shop;

import com.mypetlog.entity.base.BaseEntity;
import com.mypetlog.entity.embed.Money;
import jakarta.persistence.*;
import lombok.*;

// 주문 옵션 스냅샷 테이블
@Entity
@Table(name = "shop_order_item_options")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ShopOrderItemOption extends BaseEntity {
    /* 주문 옵션 스냅샷 테이블*/

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_item_id", nullable = false)
    private ShopOrderItem orderItem;

    @Column(length = 100, nullable = false)
    private String nameSnapshot;

    @Embedded
    private Money priceSnapshot;
}

