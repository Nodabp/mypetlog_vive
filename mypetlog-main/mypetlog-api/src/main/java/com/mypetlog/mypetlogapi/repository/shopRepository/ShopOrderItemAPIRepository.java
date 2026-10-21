package com.mypetlog.mypetlogapi.repository.shopRepository;

import com.mypetlog.entity.shop.ShopOrderItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ShopOrderItemAPIRepository extends JpaRepository<ShopOrderItem, Long> {
    List<ShopOrderItem> findByOrderId(Long orderId);

}