package com.mypetlog.mypetlogapi.repository.shopRepository;


import com.mypetlog.entity.shop.ShopOrder;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ShopOrderAPIRepository extends JpaRepository<ShopOrder, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from ShopOrder o where o.id = :id")
    Optional<ShopOrder> findForCancellation(@Param("id") Long id);
    Page<ShopOrder> findByUsersId(Long userId, Pageable pageable);
    List<ShopOrder> findByUsersId(Long userId);
}
