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
public class ShopOrderItemDetailDTO {

    private Long productId;
    private String productName;

    private Integer quantity;
    private BigDecimal unitPrice;      // 단가 (상품+옵션)
    private BigDecimal finalPrice;     // 할인 적용 후 총액

    private BigDecimal discountAmount; // 할인 금액
    private String discountType;       // PRODUCT / CATEGORY / COUPON / POINT
    private String discountSource;     // 정책명, 쿠폰명 등

    private String optionId;
    private String optionName;
    private String optionJsonSnapshot;
}

