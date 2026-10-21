package com.mypetlog.mypetlogapi.repository.shopRepository;

import com.mypetlog.entity.shop.discount.ShopDiscountPolicy;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface ShopDiscountPolicyAPIRepository extends JpaRepository<ShopDiscountPolicy, Long> {
    List<ShopDiscountPolicy> findByActiveTrueAndStartAtBeforeAndEndAtAfterOrderByPriorityAsc(
            LocalDateTime now1, LocalDateTime now2);

    List<ShopDiscountPolicy> findByActive(Boolean active);

    List<ShopDiscountPolicy> findAllByActive(Boolean active);
}
