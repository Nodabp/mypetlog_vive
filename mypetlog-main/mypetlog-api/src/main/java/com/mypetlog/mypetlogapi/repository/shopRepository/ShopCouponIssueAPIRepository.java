package com.mypetlog.mypetlogapi.repository.shopRepository;

import com.mypetlog.entity.shop.coupon.ShopCouponIssue;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface ShopCouponIssueAPIRepository extends JpaRepository<ShopCouponIssue, Long> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select i from ShopCouponIssue i where i.id=:id")
    java.util.Optional<ShopCouponIssue> findForUpdate(@org.springframework.data.repository.query.Param("id") Long id);
    List<ShopCouponIssue> findByUserIdAndUsedFalseAndCoupon_ActiveTrueAndCoupon_ValidFromBeforeAndCoupon_ValidToAfter(
            Long userId, LocalDateTime now1, LocalDateTime now2);
}
