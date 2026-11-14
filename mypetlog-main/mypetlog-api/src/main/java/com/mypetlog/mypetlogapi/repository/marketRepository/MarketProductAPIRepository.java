package com.mypetlog.mypetlogapi.repository.marketRepository;

import com.mypetlog.entity.market.MarketProduct;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface MarketProductAPIRepository extends JpaRepository<MarketProduct, Long> {
    @org.springframework.data.jpa.repository.Modifying
    @Query("update MarketProduct p set p.thumbnailUrl=:url where p.id=:id and p.thumbnailUrl is null")
    int setThumbnailIfEmpty(@org.springframework.data.repository.query.Param("id") Long id, @org.springframework.data.repository.query.Param("url") String url);
    @org.springframework.data.jpa.repository.Modifying
    @Query("update MarketProduct p set p.thumbnailUrl=null where p.id=:id")
    int clearThumbnail(@org.springframework.data.repository.query.Param("id") Long id);
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from MarketProduct p where p.id=:id")
    Optional<MarketProduct> findForUpdate(@org.springframework.data.repository.query.Param("id") Long id);
    @Query("SELECT p FROM MarketProduct p JOIN FETCH p.seller WHERE p.id = :productId")
    Optional<MarketProduct> findByIdWithSeller(Long productId);
    Page<MarketProduct> findByStatusNot(MarketProduct.Status status, Pageable pageable);
    Page<MarketProduct> findByStatusNotAndTitleContainingIgnoreCase(MarketProduct.Status status, String keyword, Pageable pageable);
    Page<MarketProduct> findBySellerIdAndStatus(Long sellerId, MarketProduct.Status status, Pageable pageable);
    Page<MarketProduct> findByStatus(MarketProduct.Status status, Pageable pageable);
    Page<MarketProduct> findBySellerId(Long sellerId, Pageable pageable);
    Page<MarketProduct> findByTitleContainingIgnoreCase(String keyword, Pageable pageable);
}
