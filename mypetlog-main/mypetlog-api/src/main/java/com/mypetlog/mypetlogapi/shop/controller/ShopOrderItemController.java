package com.mypetlog.mypetlogapi.shop.controller;

import com.mypetlog.common.core.api.ApiResponse;
import com.mypetlog.common.core.error.CustomException;
import com.mypetlog.common.core.error.ErrorCode;
import com.mypetlog.mypetlogapi.shop.dto.order.CreateOrderRequest;
import com.mypetlog.mypetlogapi.shop.dto.order.ShopOrderResponse;
import com.mypetlog.mypetlogapi.shop.service.ShopOrderItemService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/order/items")
@Tag(name = "ShopOrderItem API", description = "장바구니 주문 관련 API (사용자용)")
@RequiredArgsConstructor
public class ShopOrderItemController {

    private final ShopOrderItemService shopOrderItemService;

    @Operation(summary = "주문 생성", description = "장바구니 기준으로 주문을 생성합니다.")
    @PostMapping("/create")
    public ShopOrderResponse createOrderFromCart(
            @RequestParam Long userId,
            @RequestBody CreateOrderRequest request
    ) {
        return shopOrderItemService.createOrderFromCart(userId,request);
    }

    @PostMapping("/{orderId}/cancel")
    @Operation(summary = "주문 취소", description = "Toss 결제 주문을 취소하고 재고/쿠폰/포인트를 롤백합니다.")
    public ResponseEntity<ApiResponse<String>> cancelOrder(@PathVariable String orderId) {
        try {
            Long dbOrderId = parseOrderId(orderId);
            shopOrderItemService.cancelOrder(dbOrderId);
            return ResponseEntity.ok(ApiResponse.success("주문 취소 완료"));
        } catch (CustomException e) {
            return ResponseEntity.badRequest().body(
                    ApiResponse.error(ErrorCode.valueOf(e.getErrorCode().name()), e.getMessage())
            );
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(
                    ApiResponse.error(ErrorCode.valueOf(ErrorCode.UNKNOWN.name()), e.getMessage())
            );
        }
    }

    private Long parseOrderId(String orderIdStr) {
        /* order Id 관련 유틸*/
        try {
            String[] parts = orderIdStr.split("_");
            return Long.parseLong(parts[1]);
        } catch (Exception e) {
            throw new RuntimeException("orderId 형식이 올바르지 않습니다. orderId=" + orderIdStr, e);
        }
    }
}