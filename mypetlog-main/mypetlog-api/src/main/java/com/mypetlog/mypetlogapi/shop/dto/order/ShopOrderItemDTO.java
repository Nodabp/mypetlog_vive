package com.mypetlog.mypetlogapi.shop.dto.order;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ShopOrderItemDTO {
    private Long productId;
    private String productName;

    private Integer quantity;
    private BigDecimal price;

    private String optionId;
    private String optionName;

    private String optionJsonSnapshot;
}