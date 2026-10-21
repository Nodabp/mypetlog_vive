package com.mypetlog.mypetlogapi.shop.dto;

import com.mypetlog.common.core.commonDTO.SearchRequest;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

import java.math.BigDecimal;


@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ShopSearchRequest extends SearchRequest {

    @Schema(description = "검색어")
    private String keyword;

    @Schema(description = "최소값")
    private BigDecimal minAmount;

    @Schema(description = "최대값")
    private BigDecimal maxAmount;

}
