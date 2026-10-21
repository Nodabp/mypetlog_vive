package com.mypetlog.mypetlogapi.repository.marketRepository;

import com.mypetlog.entity.market.MarketProduct;
import com.mypetlog.entity.market.MarketTransaction;
import org.jetbrains.annotations.NotNull;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface MarketTransactionAPIRepository extends JpaRepository<MarketTransaction, Long> {

    void deleteByProduct(MarketProduct product);

    // 거래 단건 조회 시 product + buyer fetch join
    @NotNull
    @EntityGraph(attributePaths = {"product", "buyer"})
    Optional<MarketTransaction> findById(@NotNull Long id);

    // 구매자 기준 거래 목록 조회 시 product fetch join
    @EntityGraph(attributePaths = {"product"})
    Page<MarketTransaction> findByBuyerId(Long buyerId, Pageable pageable);
}
