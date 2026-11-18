package com.mypetlog.mypetlogapi.market.dto;

import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MarketFavoriteDTO {
    private Long productId;
    private String productTitle;
    private String status;
    private String thumbnailUrl;
    private BigDecimal price;
    private Long userId;
    private boolean favorited;
    private long favoriteCount;
}
