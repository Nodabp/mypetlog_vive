package com.mypetlog.mypetlogapi.repository.shopRepository;

import com.mypetlog.entity.shop.discount.ShopOrderDiscount;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShopOrderDiscountRepository extends JpaRepository<ShopOrderDiscount, Integer> {
}
