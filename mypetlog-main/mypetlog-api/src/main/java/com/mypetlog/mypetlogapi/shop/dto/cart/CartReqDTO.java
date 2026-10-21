package com.mypetlog.mypetlogapi.shop.dto.cart;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CartReqDTO {

    @Schema(description = "사용자 아이디")
    private Long userId;

    @Schema(description = "상품 아이디")
    private Long productId;

    @Schema(description = "수량")
    private Integer quantity;

    @Schema(description = "옵션 아이디")
    private Integer optionId;
}