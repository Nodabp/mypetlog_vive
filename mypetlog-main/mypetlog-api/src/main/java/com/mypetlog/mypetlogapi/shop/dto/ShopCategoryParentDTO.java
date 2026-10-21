package com.mypetlog.mypetlogapi.shop.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ShopCategoryParentDTO {

    @Schema(description = "대 카테고리 아이디", example = "1")
    private Long id;

    @Schema(description = "대 카테고리 설명", example = "위생용품")
    private String name;

    @Schema(description = "활성화 여부")
    private boolean active;

    @Schema(description = "대 카테고리 설명")
    private String description;

    @Schema(description = "자식 카테고리")
    private List<ShopCategoryDTO> children;

}
