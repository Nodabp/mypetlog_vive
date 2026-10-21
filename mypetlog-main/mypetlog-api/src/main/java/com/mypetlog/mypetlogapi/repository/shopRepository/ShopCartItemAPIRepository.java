package com.mypetlog.mypetlogapi.repository.shopRepository;

import com.mypetlog.entity.shop.ShopCartItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ShopCartItemAPIRepository extends JpaRepository<ShopCartItem, Long> {
    List<ShopCartItem> findByUsersId(Long userId);
    Optional<ShopCartItem> findByUsersIdAndProductId(Long userId, Long productId);
    int deleteByUsersIdAndProductId(Long userId, Long productId);
    void deleteByUsersId(Long userId);
    Optional<ShopCartItem> findByUsersIdAndProductIdAndOptionId (Long users_id, Long product_id, Long option_id);
    Optional<ShopCartItem> findByUsersIdAndProductIdAndOptionIdIsNull (Long users_id, Long product_id);
}
