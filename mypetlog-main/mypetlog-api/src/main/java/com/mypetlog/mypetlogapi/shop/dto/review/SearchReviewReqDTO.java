package com.mypetlog.mypetlogapi.shop.dto.review;

import com.mypetlog.common.core.commonDTO.SearchRequest;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

@Getter @Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SearchReviewReqDTO extends SearchRequest {

    @Schema(description = "상품의 아이디")
    @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Positive
    private Long productId;

    @Schema(description = "조회 키워드")
    @jakarta.validation.constraints.Size(max=200)
    private String keyword;
}
