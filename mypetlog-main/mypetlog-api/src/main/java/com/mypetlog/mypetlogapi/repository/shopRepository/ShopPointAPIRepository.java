package com.mypetlog.mypetlogapi.repository.shopRepository;

import com.mypetlog.entity.shop.point.ShopPoint;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ShopPointAPIRepository extends JpaRepository<ShopPoint, Long> {
    Optional<ShopPoint> findByUserId(Long userId);
}
