package com.mypetlog.entity.shop;

import com.mypetlog.entity.base.BaseEntity;
import com.mypetlog.entity.embed.Money;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "shop_product_options")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ShopProductOption extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id", nullable = false)
    private ShopProduct product;

    @Column(length = 100, nullable = false)
    private String name;

    @Embedded
    private Money priceDiff; // 옵션 가격 차이임.

    @Column(nullable = false)
    private Integer stock;

    @Column(nullable = false)
    private Boolean active;
}

