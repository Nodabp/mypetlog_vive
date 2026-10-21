package com.mypetlog.mypetlogapi.repository.shopRepository;

import com.mypetlog.entity.shop.ShopProductOption;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ShopProductOptionAPIRepository extends JpaRepository<ShopProductOption, Integer> {
    List<ShopProductOption> findByProductIdAndActiveTrue(Long productId);
}
