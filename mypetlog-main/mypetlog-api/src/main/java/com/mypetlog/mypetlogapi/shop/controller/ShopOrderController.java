package com.mypetlog.mypetlogapi.shop.controller;

import com.mypetlog.common.core.api.ApiResponse;
import com.mypetlog.common.core.api.PageResponse;
import com.mypetlog.common.core.commonDTO.SearchRequest;
import com.mypetlog.mypetlogapi.shop.dto.order.ShopOrderDTO;
import com.mypetlog.mypetlogapi.shop.dto.order.ShopOrderItemDTO;
import com.mypetlog.mypetlogapi.shop.dto.order.ShopOrderSearchRequest;
import com.mypetlog.mypetlogapi.shop.service.ShopOrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import org.springframework.security.core.Authentication;
import com.mypetlog.mypetlogapi.shop.security.ShopOwnership;

@RestController
@RequestMapping("/api/shop/orders")
@Tag(name = "ShopOrder API", description = "상품 주문 관련 API")
@RequiredArgsConstructor
public class ShopOrderController {

    private final ShopOrderService shopOrderService;
    private final ShopOwnership ownership;

    @Operation(summary = "본인 주문 전체 상세 조회")
    @GetMapping("/{orderId}")
    public ResponseEntity<ApiResponse<ShopOrderDTO>> getOrder(@PathVariable Long orderId, Authentication authentication) {
        ownership.order(authentication, orderId);
        return ResponseEntity.ok(ApiResponse.success(shopOrderService.getOrder(orderId)));
    }

    @Operation(summary = "사용자 주문 목록 조회 (페이징)")
    @GetMapping("/user/{userId}")
    public ResponseEntity<ApiResponse<PageResponse<ShopOrderDTO>>> getUserOrders(
            @PathVariable Long userId,
            SearchRequest request, Authentication authentication) {
        ownership.user(authentication,userId);

        PageResponse<ShopOrderDTO> response = shopOrderService.getOrdersByUser(userId, request);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @Operation(summary = "사용자 주문 검색 (페이징)", description = "검색 조건에 따라 주문 목록을 페이징 처리하여 조회합니다.")
    @GetMapping("/user/{userId}/search")
    public ResponseEntity<ApiResponse<PageResponse<ShopOrderDTO>>> searchUserOrders(
            @PathVariable Long userId,
            ShopOrderSearchRequest request, Authentication authentication) {
        ownership.user(authentication,userId);

        PageResponse<ShopOrderDTO> response = shopOrderService.searchOrders(userId, request);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @Operation(summary = "주문 상세 조회")
    @GetMapping("/{orderId}/items")
    public ResponseEntity<List<ShopOrderItemDTO>> getOrderItems(@PathVariable Long orderId, Authentication authentication) {
        ownership.order(authentication,orderId);
        List<ShopOrderItemDTO> items = shopOrderService.getOrderItems(orderId);
        return ResponseEntity.ok(items);
    }
}

