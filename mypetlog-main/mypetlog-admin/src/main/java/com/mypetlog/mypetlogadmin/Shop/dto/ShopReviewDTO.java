package com.mypetlog.mypetlogadmin.Shop.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ShopReviewDTO {
    private Long reviewId;
    private Long orderItemId;
    private Integer rating;
    private String content;
    private String imageUrl;
}