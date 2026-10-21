package com.mypetlog.entity.shop.mapped;


import com.mypetlog.entity.base.BaseEntity;
import com.mypetlog.entity.shop.ShopProduct;
import com.mypetlog.entity.user.Users;
import jakarta.persistence.*;
import lombok.*;

// 재고 이력 테이블
@Entity
@Table(name = "shop_stock_history")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ShopStockHistory extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id", nullable = false)
    private ShopProduct product;

    @Column(nullable = false)
    private Integer changeQty;

    @Column(length = 50, nullable = false)
    private String reason; // "ORDER", "RESTOCK", "RETURN" 등

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "changed_by", nullable = false)
    private Users changedBy; // 관리자 User
}

