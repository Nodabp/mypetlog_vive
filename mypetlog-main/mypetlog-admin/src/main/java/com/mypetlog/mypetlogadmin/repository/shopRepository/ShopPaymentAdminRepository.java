package com.mypetlog.mypetlogadmin.repository.shopRepository;

import com.mypetlog.entity.shop.ShopPaymentLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ShopPaymentAdminRepository extends JpaRepository<ShopPaymentLog, Long> {
    List<ShopPaymentLog> findByOrderIdOrderByIdAsc(Long orderId);
    Optional<ShopPaymentLog> findTopByOrderIdOrderByIdDesc(Long orderId);
}
