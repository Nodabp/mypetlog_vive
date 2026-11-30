package com.mypetlog.mypetlogadmin.repository.shopRepository;

import com.mypetlog.entity.shop.ShopOrderItem;
import com.mypetlog.entity.shop.ShopOrderItemOption;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ShopOrderItemAdminRepository extends JpaRepository<ShopOrderItem, Long> {
    @Query("select i from ShopOrderItem i join fetch i.product where i.order.id = :orderId order by i.id")
    List<ShopOrderItem> findWithProductByOrderId(@Param("orderId") Long orderId);

    @Query("select o from ShopOrderItemOption o where o.orderItem.order.id = :orderId order by o.id")
    List<ShopOrderItemOption> findOptionsByOrderId(@Param("orderId") Long orderId);
}
