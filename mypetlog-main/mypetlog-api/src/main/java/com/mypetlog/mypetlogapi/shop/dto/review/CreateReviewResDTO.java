package com.mypetlog.mypetlogapi.shop.dto.review;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateReviewResDTO {

    @Schema(description = "리뷰 번호")
    private Long reviewId;

    @Schema(description = "별점")
    private Integer rating;

    @Schema(description = "내용")
    private String content;

    @Schema(description = "이미지 경로")
    private String imageUrl;

    @Schema(description = "최종 업데이트일")
    private LocalDateTime updateAt;
}
