package com.mypetlog.mypetlogapi.repository.shopRepository;

import com.mypetlog.entity.shop.mapped.ShopStockHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ShopStockHistoryAPIRepository extends JpaRepository<ShopStockHistory, Long> {
    List<ShopStockHistory> findByReasonAndChangedBy_Id(String reason,Long userId);
    List<ShopStockHistory> findByProduct_Id(Long productId);
}

