package com.mypetlog.mypetlogapi.repository.marketRepository;

import com.mypetlog.entity.market.MarketProduct;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface MarketProductAPIRepository extends JpaRepository<MarketProduct, Long> {
    @Query("SELECT p FROM MarketProduct p JOIN FETCH p.seller WHERE p.id = :productId")
    Optional<MarketProduct> findByIdWithSeller(Long productId);
    Page<MarketProduct> findByStatus(MarketProduct.Status status, Pageable pageable);
    Page<MarketProduct> findBySellerId(Long sellerId, Pageable pageable);
    Page<MarketProduct> findByTitleContainingIgnoreCase(String keyword, Pageable pageable);
}
