package com.mypetlog.entity.shop.coupon;

import com.mypetlog.entity.base.BaseEntity;
import com.mypetlog.entity.embed.Money;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "shop_coupons")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ShopCoupon extends BaseEntity {

    @Column(length = 100, nullable = false)
    private String name;

    @Column(length = 50, nullable = false, unique = true)
    private String code; // 쿠폰 코드

    @Enumerated(EnumType.STRING)
    @Column(length = 20, nullable = false)
    private DiscountType discountType; // PERCENT, FIXED

    @Embedded
    private Money discountValue; // 할인 금액 or 비율

    @Column(nullable = false)
    private Long minOrderAmount; // 최소 주문 금액

    @Column(nullable = false)
    private LocalDateTime validFrom;

    @Column(nullable = false)
    private LocalDateTime validTo;

    @Column(nullable = false)
    private Boolean active;

    public enum DiscountType {PERCENT, FIXED}
}

