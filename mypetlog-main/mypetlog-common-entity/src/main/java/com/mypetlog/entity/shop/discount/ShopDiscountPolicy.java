package com.mypetlog.entity.shop.discount;

import com.mypetlog.entity.base.BaseEntity;
import com.mypetlog.entity.embed.Money;
import com.mypetlog.entity.shop.ShopCategory;
import com.mypetlog.entity.shop.ShopProduct;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "shop_discount_policies")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ShopDiscountPolicy extends BaseEntity {

    @Column(length = 100, nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(length = 20, nullable = false)
    private DiscountType discountType; // PERCENT, FIXED

    @Embedded
    private Money discountValue;

    @Column(nullable = false)
    private LocalDateTime startAt;

    @Column(nullable = false)
    private LocalDateTime endAt;

    @Column(nullable = false)
    private Integer priority; // 낮을수록 우선 적용

    @Column(nullable = false)
    private Boolean active; // true=활성, false=비활성

    @Column(nullable = false)
    private Boolean reusable; // 재활용 가능 여부 (추석/설날 등 반복 이벤트)

    public enum DiscountType { PERCENT, FIXED }
}

