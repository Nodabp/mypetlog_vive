package com.mypetlog.mypetlogapi.shop.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder

public class ShopCategoryDTO {

    @Schema(description = "카테고리 아이디")
    private Long id;
    @Schema(description = "카테고리명", example = "강아지 껌류")
    private String name;
    @Schema(description = "카테고리 설명", example = "풀무원 출시")
    private String description;
    @Schema(description = "활성화여부", example = "true")
    private boolean active;

}
