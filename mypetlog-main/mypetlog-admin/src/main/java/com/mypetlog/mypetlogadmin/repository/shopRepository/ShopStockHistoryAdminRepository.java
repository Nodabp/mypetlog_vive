package com.mypetlog.mypetlogadmin.repository.shopRepository;

import com.mypetlog.entity.shop.mapped.ShopStockHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface ShopStockHistoryAdminRepository extends JpaRepository<ShopStockHistory, Long> {
    List<ShopStockHistory> findTop20ByProductIdOrderByIdDesc(Long productId);
    List<ShopStockHistory> findByReasonInOrderByIdAsc(Collection<String> reasons);
}
