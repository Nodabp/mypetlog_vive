package com.mypetlog.mypetlogapi.shop.controller;

import com.mypetlog.common.core.api.ApiResponse;
import com.mypetlog.common.core.api.PageResponse;
import com.mypetlog.common.core.commonDTO.SearchRequest;
import com.mypetlog.mypetlogapi.shop.dto.ShopCategoryParentDTO;
import com.mypetlog.mypetlogapi.shop.dto.ShopProductDTO;
import com.mypetlog.mypetlogapi.shop.dto.ShopSearchRequest;
import com.mypetlog.mypetlogapi.shop.service.ShopCategoryService;
import com.mypetlog.mypetlogapi.shop.service.ShopProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Nullable;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/shop/products")
@Tag(name = "ShopProduct API", description = "상품 관련 API")
@RequiredArgsConstructor
public class ShopProductController {

    private final ShopProductService shopProductService;
    private final ShopCategoryService shopCategoryService;

    @PreAuthorize("permitAll()")
    @Operation(summary = "전체상품 조회 (페이징)", description = "전체 상품들을 페이징 처리하여 조회합니다.")
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<ShopProductDTO>>> getAllProducts(@ModelAttribute SearchRequest request) {
        PageResponse<ShopProductDTO> response = shopProductService.getAllActiveProducts(request);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @PreAuthorize("permitAll()")
    @Operation(summary = "카테고리별 상품 조회 (페이징)", description = "카테고리별 상품을 페이징 처리하여 조회합니다.")
    @GetMapping("/category/{categoryId}")
    public ResponseEntity<ApiResponse<PageResponse<ShopProductDTO>>> getProductsByCategory(
            @PathVariable Long categoryId, @ModelAttribute SearchRequest request) {

        PageResponse<ShopProductDTO> response = shopProductService.getProductsByCategory(categoryId, request);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @PreAuthorize("permitAll()")
    @Operation(summary = "단건상품 조회", description = "단건 상품을 조회합니다.")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ShopProductDTO>> getProduct(@PathVariable Long id) {
        ShopProductDTO dto = shopProductService.getProductById(id);
        return ResponseEntity.ok(ApiResponse.success(dto));
    }
    @PreAuthorize("permitAll()")
    @Operation(summary = "부모 카테고리 리스트 조회", description = "부모 포함 카테고리 리스트를 조회합니다.")
    @GetMapping("/category/parent/hierarchy")
    public ResponseEntity<ApiResponse<List<ShopCategoryParentDTO>>> getCategories() {

        List<ShopCategoryParentDTO> dtos = shopCategoryService.getCategoryHierarchy();
        return ResponseEntity.ok(ApiResponse.success(dtos, "카테고리 반환 완료"));
    }
    @PreAuthorize("permitAll()")
    @Operation(summary = "상품 목록 조회 및 검색", description = "부모 id 기준 상품 목록을 조회, 검색 합니다.")
    @GetMapping({"/category/parent", "/category/parent/{id}"})
    public ResponseEntity<ApiResponse<PageResponse<ShopProductDTO>>> getCategoriesById(
            @PathVariable(value = "id", required = false) Long id,
            @ModelAttribute ShopSearchRequest request
    ) {
        PageResponse<ShopProductDTO> dtos = shopProductService.searchProductsByCategory(id, request);
        return ResponseEntity.ok(ApiResponse.success(dtos));
    }
}
