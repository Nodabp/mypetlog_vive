package com.mypetlog.entity.shop;

import com.mypetlog.entity.base.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "shop_product_images")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ShopProductImage extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id", nullable = false)
    private ShopProduct product;

    @Column(length = 255, nullable = false)
    private String imageUrl;

    @Column(nullable = false)
    private Boolean isMain;
}

