package com.mypetlog.mypetlogapi.shop.dto;

import lombok.*;
import java.math.BigDecimal;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ShopProductDTO {
    private Long id;
    private String name;
    private String description;
    private BigDecimal price;
    private Integer stock;
    private String thumbnailUrl;

    private Boolean active;
    private Long categoryId;
    private String categoryName;
    private List<OptionDTO> options;
    private List<String> imageUrls;

    private BigDecimal discountAmount;   // 할인 금액
    private BigDecimal discountRate;    // 할인율
    private String discountType;        // 할인종류
    private BigDecimal finalPrice;       // 최종 가격
    private String discountSource;       // "PRODUCT", "CATEGORY" 등

    @Data
    @Builder
    public static class OptionDTO {
        private Long id;
        private String name;
        private BigDecimal priceDiff;
        private Integer stock;
    }
}


