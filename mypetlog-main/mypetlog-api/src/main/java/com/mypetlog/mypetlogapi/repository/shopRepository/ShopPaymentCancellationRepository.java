package com.mypetlog.mypetlogapi.repository.shopRepository;

import com.mypetlog.entity.shop.ShopPaymentCancellation;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ShopPaymentCancellationRepository extends JpaRepository<ShopPaymentCancellation, Long> {
    /** Callers lock the order row first; this keeps the order -> cancellation lock order. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from ShopPaymentCancellation c where c.order.id = :orderId")
    Optional<ShopPaymentCancellation> findForUpdateByOrderId(@Param("orderId") Long orderId);

    Optional<ShopPaymentCancellation> findByOrderId(Long orderId);
}
