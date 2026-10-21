package com.mypetlog.mypetlogapi.repository.shopRepository;

import com.mypetlog.entity.shop.ShopPaymentLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ShopPaymentLogRepository extends JpaRepository<ShopPaymentLog, Integer> {
    Optional<ShopPaymentLog> findTopByOrderIdAndMethodOrderByCreatedAtDesc(Long orderId, String toss);

    Optional<ShopPaymentLog> findTopByOrderIdOrderByCreatedAtDesc(Long orderId);
}
