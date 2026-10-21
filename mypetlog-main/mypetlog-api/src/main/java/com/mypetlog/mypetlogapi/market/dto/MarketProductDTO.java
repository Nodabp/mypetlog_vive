package com.mypetlog.mypetlogapi.market.dto;

import com.mypetlog.entity.market.MarketProduct;
import com.mypetlog.entity.user.Users;
import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MarketProductDTO {
    private Long id;
    private Long sellerId;
    private String sellerName;
    private String title;
    private String description;
    private BigDecimal price;
    private String conditionGrade;
    private String status;      // ACTIVE, RESERVED, SOLD, HIDDEN
    private String thumbnailUrl;
}