package com.mypetlog.mypetlogapi.shop.dto.review;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateReviewReqDTO {

    @Schema(description = "유저의 아이디")
    private Long userId;

    @Schema(description = "주문 중에 상품 아이디")
    private Long orderProductId;

    @Schema(description = "별점")
    private Integer rating;

    @Schema(description = "내용")
    private String content;

    @Schema(description = "이미지 경로")
    private String imageUrl;

}
