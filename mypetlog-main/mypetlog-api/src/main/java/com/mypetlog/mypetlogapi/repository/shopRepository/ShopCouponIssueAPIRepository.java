package com.mypetlog.mypetlogapi.repository.shopRepository;

import com.mypetlog.entity.shop.coupon.ShopCouponIssue;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface ShopCouponIssueAPIRepository extends JpaRepository<ShopCouponIssue, Long> {
    List<ShopCouponIssue> findByUserIdAndUsedFalseAndCoupon_ActiveTrueAndCoupon_ValidFromBeforeAndCoupon_ValidToAfter(
            Long userId, LocalDateTime now1, LocalDateTime now2);
}
