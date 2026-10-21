package com.mypetlog.mypetlogapi.repository.shopRepository;

import com.mypetlog.entity.shop.ShopCategory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ShopCategoryAPIRepository extends JpaRepository<ShopCategory, Long> {
    List<ShopCategory> findByParentIsNull(); // 대카테고리
    List<ShopCategory> findByParent(ShopCategory parent);

    List<ShopCategory> findByParentId(Long parentCategoryId);
}
