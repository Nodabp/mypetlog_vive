package com.mypetlog.mypetlogadmin.repository.shopRepository;

import com.mypetlog.entity.shop.ShopProduct;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ShopProductAdminRepository extends JpaRepository<ShopProduct, Long>, JpaSpecificationExecutor<ShopProduct> {
    /** Single-row lock for stock adjustment; never combined with other product locks (no ordering cycle). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from ShopProduct p where p.id = :id and p.deletedAt is null")
    Optional<ShopProduct> findForUpdate(@Param("id") Long id);

    Optional<ShopProduct> findByIdAndDeletedAtIsNull(Long id);
}
