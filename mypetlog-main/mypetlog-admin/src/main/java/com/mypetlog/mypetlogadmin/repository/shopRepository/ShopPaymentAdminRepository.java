package com.mypetlog.mypetlogadmin.repository.shopRepository;

import com.mypetlog.entity.shop.ShopPaymentLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ShopPaymentAdminRepository extends JpaRepository<ShopPaymentLog, Long> {
    List<ShopPaymentLog> findByOrderIdOrderByIdAsc(Long orderId);
    Optional<ShopPaymentLog> findTopByOrderIdOrderByIdDesc(Long orderId);

    /** Latest payment log of CREATED orders whose approval is unsettled (design section 6.3). */
    @org.springframework.data.jpa.repository.Query("select l from ShopPaymentLog l join fetch l.order o where l.status in :statuses and o.status = com.mypetlog.entity.shop.ShopOrder.Status.CREATED "
            + "and l.id = (select max(l2.id) from ShopPaymentLog l2 where l2.order = l.order) order by l.id desc")
    List<ShopPaymentLog> findUnsettledApprovals(@org.springframework.data.repository.query.Param("statuses") java.util.Collection<String> statuses,
                                                org.springframework.data.domain.Pageable pageable);
}
