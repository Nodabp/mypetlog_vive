package com.mypetlog.mypetlogapi.repository.marketRepository;

import com.mypetlog.entity.market.MarketComment;
import com.mypetlog.entity.market.MarketProduct;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MarketCommentAPIRepository extends JpaRepository<MarketComment, Long> {
    Page<MarketComment> findByProduct(MarketProduct product, Pageable pageable);
    void deleteByProduct(MarketProduct product);
}
