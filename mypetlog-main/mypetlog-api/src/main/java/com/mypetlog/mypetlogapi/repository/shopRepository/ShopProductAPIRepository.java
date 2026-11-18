package com.mypetlog.mypetlogapi.repository.shopRepository;

import aj.org.objectweb.asm.commons.Remapper;
import com.mypetlog.entity.shop.ShopProduct;
import com.mypetlog.mypetlogapi.shop.dto.ShopProductDTO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ShopProductAPIRepository extends JpaRepository<ShopProduct, Long> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from ShopProduct p where p.id=:id")
    java.util.Optional<ShopProduct> findForStockUpdate(@Param("id") Long id);
    Page<ShopProduct> findByActiveTrue(Pageable pageable); // 활성화된 상품 조회
    Page<ShopProduct> findByCategoryId(Long categoryId, Pageable pageable);
    Page<ShopProduct> findByCategoryIdIn(List<Long> categoryIds, Pageable pageable);
}
