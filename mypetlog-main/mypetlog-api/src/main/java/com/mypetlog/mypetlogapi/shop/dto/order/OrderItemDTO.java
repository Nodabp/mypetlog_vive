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
public class OrderItemDTO {
    private Long orderItemId;
    private Long productId;
    private String productName;
    private Integer quantity;
    private BigDecimal unitPrice;
    private BigDecimal finalPrice;
    private BigDecimal discountAmount;
    private String discountType; // PRODUCT, CATEGORY, COUPON, POINT
    private String discountSource;
    private String optionName;
}
