package com.mypetlog.entity.shop.discount;

import com.mypetlog.entity.base.BaseEntity;
import com.mypetlog.entity.shop.ShopOrder;
import com.mypetlog.entity.shop.ShopOrderItem;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "shop_order_discount")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ShopOrderDiscount extends BaseEntity {

    // 어떤 주문에 속하는지
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id")
    private ShopOrder order;

    // 어떤 아이템에 속하는지 (NULL 허용: 주문 단위 할인일 수도 있음)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_item_id")
    private ShopOrderItem orderItem;

    // 할인 종류: PRODUCT / CATEGORY / COUPON / POINT
    @Enumerated(EnumType.STRING)
    private DiscountType discountType;

    // 참조 키 (쿠폰ID, 정책ID, 포인트내역ID 등)
    @Column
    private Long referenceId;

    // 실제 할인 금액
    @Column
    private Integer discountAmount;

    // 적용 우선순위
    @Column
    private Integer priority;

    public enum DiscountType {
        PRODUCT,
        CATEGORY,
        COUPON,
        POINT
    }
}

