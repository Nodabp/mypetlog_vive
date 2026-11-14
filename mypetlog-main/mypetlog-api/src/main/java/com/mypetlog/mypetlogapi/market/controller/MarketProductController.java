package com.mypetlog.mypetlogapi.market.controller;

import com.mypetlog.common.core.api.ApiResponse;
import com.mypetlog.common.core.api.PageResponse;
import com.mypetlog.common.core.commonDTO.SearchRequest;
import com.mypetlog.entity.embed.Money;
import com.mypetlog.entity.market.MarketProduct;
import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogapi.market.dto.MarketProductDTO;
import com.mypetlog.mypetlogapi.market.service.MarketProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import com.mypetlog.mypetlogapi.market.security.MarketAccess;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/market/products")
@RequiredArgsConstructor
@Tag(name = "MarketProduct API", description = "중고거래 상품 관련 API")
public class MarketProductController {
    private final MarketAccess access;

    private final MarketProductService marketProductService;

    @Operation(summary = "전체 상품 조회", description = "상태 무관하게 전체 상품 목록을 조회합니다.")
    @GetMapping("/all")
    public ResponseEntity<ApiResponse<PageResponse<MarketProductDTO>>> getAllProducts(SearchRequest request) {
        PageResponse<MarketProductDTO> pageResponse = marketProductService.getAllProducts(request);
        return ResponseEntity.ok(ApiResponse.success(pageResponse));
    }

    @Operation(summary = "상태별 상품 조회", description = "상품 상태(ACTIVE, SOLD 등)별로 목록을 조회합니다.")
    @GetMapping("/status")
    public ResponseEntity<ApiResponse<PageResponse<MarketProductDTO>>> getProductsByStatus(
            @RequestParam MarketProduct.Status status,
            Authentication authentication, SearchRequest request
    ) {
        if(status==MarketProduct.Status.HIDDEN) return ResponseEntity.ok(ApiResponse.success(marketProductService.getHiddenProductsBySeller(access.user(authentication).getId(),request)));
        PageResponse<MarketProductDTO> pageResponse = marketProductService.getProductsByStatus(status, request);
        return ResponseEntity.ok(ApiResponse.success(pageResponse));
    }

    @Operation(summary = "본인 판매 상품 조회 (페이징)", description = "로그인한 사용자의 판매 상품 목록을 페이징 처리하여 조회합니다.")
    @GetMapping("/my-products")
    public ResponseEntity<ApiResponse<PageResponse<MarketProductDTO>>> getMyProducts(
            Authentication authentication,
            SearchRequest request) {
        Users user=access.user(authentication);

        PageResponse<MarketProductDTO> response = marketProductService.getProductsBySeller(user.getId(), request);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @Operation(summary = "상품 단건 조회", description = "상품 ID로 단건 조회합니다.")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<MarketProductDTO>> getProduct(@PathVariable Long id, Authentication authentication) {
        access.visible(authentication,id);
        MarketProductDTO product = marketProductService.getProduct(id);
        return ResponseEntity.ok(ApiResponse.success(product));
    }

    @Operation(summary = "상품 생성", description = "새로운 중고 상품을 등록합니다.")
    @PostMapping
    public ResponseEntity<ApiResponse<MarketProductDTO>> createProduct(@jakarta.validation.Valid @RequestBody MarketProductDTO dto,
                                                                       Authentication authentication) {
        Users user=access.user(authentication);

        if(dto.getSellerId()!=null && !dto.getSellerId().equals(user.getId())) throw new com.mypetlog.common.core.error.CustomException(com.mypetlog.common.core.error.ErrorCode.NO_PERMISSION);
        Money price = new Money();
        price.setAmount(dto.getPrice());

        MarketProduct product = MarketProduct.builder()
                .seller(user)
                .title(dto.getTitle())
                .description(dto.getDescription())
                .price(price)
                .conditionGrade(dto.getConditionGrade())
                .status(MarketProduct.Status.ACTIVE)
                .thumbnailUrl(dto.getThumbnailUrl())
                .build();

        MarketProductDTO created = marketProductService.createProduct(product);
        return ResponseEntity.ok(ApiResponse.success(created));
    }

    @Operation(summary = "상품 수정", description = "기존 상품 정보를 수정합니다.")
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<MarketProductDTO>> updateProduct(@PathVariable Long id,
                                                                       @RequestBody MarketProductDTO dto,
                                                                       Authentication authentication) {
        Users user=access.user(authentication);

        Money price = new Money();
        price.setAmount(dto.getPrice());

        MarketProduct updateData = MarketProduct.builder()
                .title(dto.getTitle())
                .description(dto.getDescription())
                .price(price)
                .conditionGrade(dto.getConditionGrade())
                .status(dto.getStatus() != null
                        ? Enum.valueOf(MarketProduct.Status.class, dto.getStatus())
                        : null)
                .thumbnailUrl(dto.getThumbnailUrl())
                .build();


        MarketProductDTO updated = marketProductService.updateProduct(id, updateData, user);
        return ResponseEntity.ok(ApiResponse.success(updated));
    }

    @Operation(summary = "상품 삭제", description = "로그인한 사용자가 등록한 상품을 삭제합니다.")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteProduct(@PathVariable Long id,
                                              Authentication authentication) {
        Users user=access.user(authentication);

        marketProductService.deleteProduct(id, user);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "상품 검색 (제목 기준, 페이징)", description = "상품 제목으로 검색하여 페이징 처리된 목록을 조회합니다.")
    @GetMapping("/search")
    public ResponseEntity<ApiResponse<PageResponse<MarketProductDTO>>> searchProducts(
            @RequestParam String keyword,
            SearchRequest request) {

        PageResponse<MarketProductDTO> response = marketProductService.searchProducts(keyword, request);
        return ResponseEntity.ok(ApiResponse.success(response));
    }
}
