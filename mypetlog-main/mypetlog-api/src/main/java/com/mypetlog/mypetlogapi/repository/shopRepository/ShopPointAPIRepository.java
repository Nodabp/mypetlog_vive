package com.mypetlog.mypetlogapi.repository.shopRepository;

import com.mypetlog.entity.shop.point.ShopPoint;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ShopPointAPIRepository extends JpaRepository<ShopPoint, Long> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select p from ShopPoint p where p.user.id=:userId")
    Optional<ShopPoint> findForUpdateByUserId(@org.springframework.data.repository.query.Param("userId") Long userId);
    Optional<ShopPoint> findByUserId(Long userId);
}
