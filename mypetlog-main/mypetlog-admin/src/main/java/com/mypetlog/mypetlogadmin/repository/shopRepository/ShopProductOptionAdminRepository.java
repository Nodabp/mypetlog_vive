package com.mypetlog.mypetlogadmin.repository.shopRepository;

import com.mypetlog.entity.shop.ShopProductOption;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ShopProductOptionAdminRepository extends JpaRepository<ShopProductOption, Long> {
    List<ShopProductOption> findByProductIdAndDeletedAtIsNullOrderByIdAsc(Long productId);
}
