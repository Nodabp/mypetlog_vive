package com.mypetlog.mypetlogapi.shop.dto.cart;


import com.mypetlog.entity.embed.Money;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CartResDTO {

    private Long id;

    private Long productId;

    private Long optionId;

    private String productName;

    private String optionName;

    private Integer quantity;

    private Money price;

    private Money finalPrice;

    private String imageUrl;

    private BigDecimal discountAmount;
    private BigDecimal discountRate;
    private String discountType;
    private String discountSource;

}
