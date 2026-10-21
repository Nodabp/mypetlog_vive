package com.mypetlog.mypetlogapi.repository.shopRepository;

import com.mypetlog.entity.shop.ShopProductImage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ShopProductImageAPIRepository extends JpaRepository<ShopProductImage, Integer> {
    List<ShopProductImage> findByProductId(Long productId);
    int countByProductId(Long productId);
    Optional<ShopProductImage> findByProductIdAndImageUrl(Long productId, String imageUrl);
    Optional<ShopProductImage> findFirstByProductId(Long productId);
}
