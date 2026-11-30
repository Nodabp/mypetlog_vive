package com.mypetlog.mypetlogadmin.repository.shopRepository;

import com.mypetlog.entity.shop.ShopPaymentCancellation;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ShopCancellationAdminRepository extends JpaRepository<ShopPaymentCancellation, Long> {
    /** Taken after the order lock (API order: order -> cancellation). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from ShopPaymentCancellation c where c.order.id = :orderId")
    Optional<ShopPaymentCancellation> findForUpdateByOrderId(@Param("orderId") Long orderId);

    Optional<ShopPaymentCancellation> findByOrderId(Long orderId);

    List<ShopPaymentCancellation> findTop200ByStatusInOrderByIdDesc(Collection<ShopPaymentCancellation.Status> statuses);

    List<ShopPaymentCancellation> findByOrderIdIn(Collection<Long> orderIds);
}
