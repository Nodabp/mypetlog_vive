package com.mypetlog.mypetlogapi.repository.shopRepository;

import com.mypetlog.entity.shop.mapped.ShopDiscountPolicyCategory;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShopDiscountPolicyCategoryRepository extends JpaRepository<ShopDiscountPolicyCategory, Long> {
}
