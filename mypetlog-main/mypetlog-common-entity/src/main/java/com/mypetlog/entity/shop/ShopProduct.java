package com.mypetlog.entity.shop;

import com.mypetlog.entity.base.BaseEntity;
import com.mypetlog.entity.embed.Money;
import com.mypetlog.entity.support.Vendor;
import lombok.*;
import jakarta.persistence.*;

@Entity
@Table(name = "shop_products")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ShopProduct extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "vendor_id", nullable = false)
    private Vendor vendor;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id", nullable = false)
    private ShopCategory category;

    @Column(length = 150, nullable = false)
    private String name;

    @Column(length = 4000)
    private String description;

    @Embedded
    private Money price;

    @Column(nullable = false)
    private Integer stock;

    @Column(length = 255)
    private String thumbnailUrl;

    @Column(nullable = false)
    private Boolean active;
}
