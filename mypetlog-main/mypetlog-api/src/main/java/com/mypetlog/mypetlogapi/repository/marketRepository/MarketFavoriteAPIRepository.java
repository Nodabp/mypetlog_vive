package com.mypetlog.mypetlogapi.repository.marketRepository;

import com.mypetlog.entity.market.MarketFavorite;
import com.mypetlog.entity.market.MarketProduct;
import com.mypetlog.entity.user.Users;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MarketFavoriteAPIRepository extends JpaRepository<MarketFavorite, Long> {
    Optional<MarketFavorite> findByUsersAndProduct(Users user, MarketProduct product);
    long countByProduct(MarketProduct product);
    Page<MarketFavorite> findByUsersIdAndProductStatusNot(Long userId, MarketProduct.Status status, Pageable pageable);
    void deleteByProduct(MarketProduct product);
    boolean existsByUsersAndProduct(Users user, MarketProduct product);
    void deleteByUsersAndProduct(Users user, MarketProduct product);
}

