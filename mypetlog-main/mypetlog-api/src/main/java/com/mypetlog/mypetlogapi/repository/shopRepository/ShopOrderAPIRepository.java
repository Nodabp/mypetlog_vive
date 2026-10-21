package com.mypetlog.mypetlogapi.repository.shopRepository;


import com.mypetlog.entity.shop.ShopOrder;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ShopOrderAPIRepository extends JpaRepository<ShopOrder, Long> {
    Page<ShopOrder> findByUsersId(Long userId, Pageable pageable);
    List<ShopOrder> findByUsersId(Long userId);
}