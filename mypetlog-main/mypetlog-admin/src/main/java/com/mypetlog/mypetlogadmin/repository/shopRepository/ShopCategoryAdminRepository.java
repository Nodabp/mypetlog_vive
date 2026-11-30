package com.mypetlog.mypetlogadmin.repository.shopRepository;

import com.mypetlog.entity.shop.ShopCategory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ShopCategoryAdminRepository extends JpaRepository<ShopCategory, Long> {
    List<ShopCategory> findByDeletedAtIsNullOrderByNameAsc();
}
