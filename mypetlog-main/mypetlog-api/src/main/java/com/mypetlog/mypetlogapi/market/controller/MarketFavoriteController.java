package com.mypetlog.mypetlogapi.market.controller;

import com.mypetlog.common.core.api.ApiResponse;
import com.mypetlog.common.core.api.PageResponse;
import com.mypetlog.common.core.commonDTO.SearchRequest;
import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogapi.market.dto.MarketFavoriteDTO;
import com.mypetlog.mypetlogapi.market.service.MarketFavoriteService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/market/favorites")
@RequiredArgsConstructor
@Tag(name = "Market Favorite API", description = "상품 찜 관련 API")
public class MarketFavoriteController {

    private final MarketFavoriteService marketFavoriteService;

    @Operation(summary = "상품 찜 추가", description = "사용자가 상품을 찜합니다.")
    @PostMapping("/{productId}")
    public ResponseEntity<ApiResponse<MarketFavoriteDTO>> addFavorite(
            @PathVariable Long productId,
            @AuthenticationPrincipal Users user
    ) {
        MarketFavoriteDTO dto = marketFavoriteService.addFavorite(productId, user);
        return ResponseEntity.ok(ApiResponse.success(dto));
    }

    @Operation(summary = "상품 찜 취소", description = "사용자가 상품 찜을 취소합니다.")
    @DeleteMapping("/{productId}")
    public ResponseEntity<ApiResponse<MarketFavoriteDTO>> removeFavorite(
            @PathVariable Long productId,
            @AuthenticationPrincipal Users user
    ) {
        MarketFavoriteDTO dto = marketFavoriteService.removeFavorite(productId, user);
        return ResponseEntity.ok(ApiResponse.success(dto));
    }

    @Operation(summary = "상품 찜 상태 조회", description = "사용자가 해당 상품을 찜했는지 상태를 조회합니다.")
    @GetMapping("/{productId}/status")
    public ResponseEntity<ApiResponse<MarketFavoriteDTO>> getFavoriteStatus(
            @PathVariable Long productId,
            @AuthenticationPrincipal Users user
    ) {
        MarketFavoriteDTO dto = marketFavoriteService.getFavoriteStatus(productId, user);
        return ResponseEntity.ok(ApiResponse.success(dto));
    }

    @Operation(summary = "나의 찜 목록 조회", description = "사용자가 찜한 상품 목록을 페이징 처리하여 조회합니다.")
    @GetMapping("/my")
    public ResponseEntity<ApiResponse<PageResponse<MarketFavoriteDTO>>> getMyFavorites(
            @AuthenticationPrincipal Users user,
            SearchRequest request
    ) {
        PageResponse<MarketFavoriteDTO> pageResponse = marketFavoriteService.getMyFavorites(user.getId(), request);
        return ResponseEntity.ok(ApiResponse.success(pageResponse));
    }
}
