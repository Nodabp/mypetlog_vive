package com.mypetlog.mypetlogadmin.shop.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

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

    @Data
    @Builder
    public static class OptionDTO {
        private Long id;
        private String name;
        private BigDecimal priceDiff;
        private Integer stock;
    }
}


