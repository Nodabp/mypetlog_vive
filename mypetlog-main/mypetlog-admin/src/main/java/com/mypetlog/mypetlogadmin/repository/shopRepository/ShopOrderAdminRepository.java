package com.mypetlog.mypetlogadmin.repository.shopRepository;

import com.mypetlog.entity.shop.ShopOrder;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ShopOrderAdminRepository extends JpaRepository<ShopOrder, Long>, JpaSpecificationExecutor<ShopOrder> {
    /** Same row lock the API cancellation T1 takes first, so status changes and cancellations serialize. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from ShopOrder o where o.id = :id")
    Optional<ShopOrder> findForUpdate(@Param("id") Long id);
}
