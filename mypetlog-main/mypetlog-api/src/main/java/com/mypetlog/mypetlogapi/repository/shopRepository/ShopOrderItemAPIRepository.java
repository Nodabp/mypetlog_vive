package com.mypetlog.mypetlogapi.repository.shopRepository;

import com.mypetlog.entity.shop.ShopOrderItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ShopOrderItemAPIRepository extends JpaRepository<ShopOrderItem, Long> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select i from ShopOrderItem i join fetch i.order o where o.users.id=:userId and i.product.id=:productId and o.status=:status order by o.id,i.id")
    List<ShopOrderItem> findReviewCandidatesForUpdate(@org.springframework.data.repository.query.Param("userId") Long userId,
            @org.springframework.data.repository.query.Param("productId") Long productId,
            @org.springframework.data.repository.query.Param("status") com.mypetlog.entity.shop.ShopOrder.Status status);
    List<ShopOrderItem> findByOrderId(Long orderId);

}
