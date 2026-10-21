package com.mypetlog.mypetlogapi.shop.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder

public class ShopReviewDTO {

    @Schema(description = "리뷰 pk")
    private Long reviewId;

    @Schema(description = "주문 pk")
    private Long orderItemId;

    @Schema(description = "별점")
    private Integer rating;

    @Schema(description = "내용")
    private String content;

    @Schema(description = "이미지 주소")
    private String imageUrl;
}