package com.mypetlog.mypetlogapi.repository.shopRepository;

import com.mypetlog.entity.shop.mapped.ShopDiscountPolicyProduct;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShopDiscountPolicyProductsRepository extends JpaRepository<ShopDiscountPolicyProduct, Long> {
}
