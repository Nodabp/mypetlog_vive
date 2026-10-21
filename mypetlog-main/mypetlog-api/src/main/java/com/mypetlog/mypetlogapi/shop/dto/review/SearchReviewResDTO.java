package com.mypetlog.mypetlogapi.shop.dto.review;

import com.mypetlog.mypetlogapi.shop.dto.ShopReviewDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SearchReviewResDTO {

    @Schema(description = "별점 평균")
    private Integer rating;

    @Schema(description = "리뷰들")
    List<SearchReviewDetailDTO> reviews;
}



