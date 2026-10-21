package com.mypetlog.mypetlogapi.shop.util;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DiscountResult {

    private BigDecimal originalPrice;
    private BigDecimal finalPrice;

    private BigDecimal discountAmount;
    private BigDecimal discountRate;

    private String discountType;
    private String discountSource;
}
