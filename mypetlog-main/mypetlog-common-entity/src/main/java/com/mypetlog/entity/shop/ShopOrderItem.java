package com.mypetlog.entity.shop;


import com.mypetlog.entity.base.BaseEntity;
import com.mypetlog.entity.embed.Money;
import lombok.*;
import jakarta.persistence.*;

@Entity
@Table(name = "shop_order_items")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ShopOrderItem extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", nullable = false)
    private ShopOrder order;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id", nullable = false)
    private ShopProduct product;

    @Embedded
    private Money unitPrice;

    @Column(nullable = false)
    private Integer quantity;

    @Column(length = 200)
    private String optionJsonSnapshot;
}
