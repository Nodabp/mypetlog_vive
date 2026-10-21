package com.mypetlog.mypetlogapi.shop.controller;

import com.mypetlog.common.core.api.ApiResponse;
import com.mypetlog.mypetlogapi.shop.dto.ShopProductDTO;
import com.mypetlog.mypetlogapi.shop.service.ShopProductFileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/product-files")
@RequiredArgsConstructor
@Tag(name = "ShopProductFile API", description = "상품 이미지 관련 API")
public class ShopProductFileController {

    private final ShopProductFileService shopProductFileService;

    @Operation(summary = "상품 이미지 업로드",
            description = "상품에 이미지를 업로드하고 DTO에 URL을 반영합니다.")
    @PostMapping(value = "/{productId}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<ShopProductDTO> uploadProductImage(
            @PathVariable Long productId,
            @RequestParam MultipartFile file
    ) {
        ShopProductDTO updatedProduct = shopProductFileService.uploadProductImage(productId, file);
        return ApiResponse.success(updatedProduct, "상품 이미지 업로드 완료");
    }

    @Operation(summary = "상품 이미지 삭제",
            description = "상품 이미지 및 썸네일을 삭제합니다.")
    @DeleteMapping("/{productId}")
    public ApiResponse<Void> deleteProductImage(
            @PathVariable Long productId,
            @RequestParam String imageUrl
    ) {
        shopProductFileService.deleteProductImage(productId, imageUrl);
        return ApiResponse.success(null, "상품 이미지 삭제 완료");
    }
}
