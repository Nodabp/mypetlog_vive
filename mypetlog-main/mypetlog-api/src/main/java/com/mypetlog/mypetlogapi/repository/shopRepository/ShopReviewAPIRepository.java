package com.mypetlog.mypetlogapi.repository.shopRepository;

import com.mypetlog.entity.shop.ShopReview;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ShopReviewAPIRepository extends JpaRepository<ShopReview, Long> {

    @Query("""
    SELECT r FROM ShopReview r
    JOIN r.orderItem oi
    JOIN oi.order o
    JOIN o.users u
    WHERE u.id = :userId
""")
    Page<ShopReview> findByOrderItemOrderUsers_Id2(@Param("userId") Long userId, Pageable pageable);
    Page<ShopReview> findByOrderItemOrderUsers_Id(Long userId, Pageable pageable);
    Page<ShopReview> findByOrderItemProduct_Id(Long productId, Pageable pageable);
    List<ShopReview> findByOrderItemProduct_Id(Long productId);
    boolean existsByOrderItem_Id(Long orderItemId);

}