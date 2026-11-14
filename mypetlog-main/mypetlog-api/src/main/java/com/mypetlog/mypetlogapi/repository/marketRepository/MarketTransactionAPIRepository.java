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

    boolean existsByProduct(MarketProduct product);
    Optional<MarketTransaction> findFirstByProductIdAndBuyerIdAndStatusIn(Long productId, Long buyerId, java.util.Collection<MarketTransaction.Status> statuses);
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select t from MarketTransaction t where t.id=:id")
    Optional<MarketTransaction> findForUpdate(@org.springframework.data.repository.query.Param("id") Long id);
    void deleteByProduct(MarketProduct product);

    // 거래 단건 조회 시 product + buyer fetch join
    @NotNull
    @EntityGraph(attributePaths = {"product", "buyer"})
    Optional<MarketTransaction> findById(@NotNull Long id);

    @EntityGraph(attributePaths={"product","buyer"})
    Page<MarketTransaction> findByProductSellerId(Long sellerId, Pageable pageable);

    // 구매자 기준 거래 목록 조회 시 product fetch join
    @EntityGraph(attributePaths = {"product"})
    Page<MarketTransaction> findByBuyerId(Long buyerId, Pageable pageable);
}
