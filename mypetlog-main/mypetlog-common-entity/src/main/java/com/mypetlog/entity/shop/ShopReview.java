package com.mypetlog.entity.shop;


import com.mypetlog.entity.base.BaseEntity;
import lombok.*;
import jakarta.persistence.*;

@Entity
@Table(name = "shop_reviews",
        uniqueConstraints = @UniqueConstraint(name = "uq_shop_review", columnNames = {"order_item_id"})
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder

public class ShopReview extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_item_id", nullable = false)
    private ShopOrderItem orderItem;

    @Column(nullable = false)
    private Integer rating; // 1~5

    @Column(length = 1000)
    private String content;

    @Column(length = 255)
    private String imageUrl;
}
