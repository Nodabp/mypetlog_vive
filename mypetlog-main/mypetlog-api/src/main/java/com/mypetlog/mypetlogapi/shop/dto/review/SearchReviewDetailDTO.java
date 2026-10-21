package com.mypetlog.mypetlogapi.shop.dto.review;

import com.mypetlog.mypetlogapi.shop.dto.ShopReviewDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

@Getter@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class SearchReviewDetailDTO {

    @Schema(description = "리뷰들")
    private ShopReviewDTO review;

    @Schema(description = "리뷰어 닉네임")
    private String reviewerNickname;
}
