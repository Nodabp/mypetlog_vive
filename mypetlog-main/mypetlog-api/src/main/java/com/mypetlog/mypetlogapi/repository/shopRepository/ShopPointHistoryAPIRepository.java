package com.mypetlog.mypetlogapi.repository.shopRepository;

import com.mypetlog.entity.shop.point.ShopPointHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ShopPointHistoryAPIRepository extends JpaRepository<ShopPointHistory, Long> {
    List<ShopPointHistory> findByOrderId(Long orderId);
    List<ShopPointHistory> findByUserIdOrderByCreatedAtDesc(Long userId);
}
