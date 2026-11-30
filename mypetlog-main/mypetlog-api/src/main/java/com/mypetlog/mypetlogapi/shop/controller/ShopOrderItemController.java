package com.mypetlog.mypetlogapi.shop.controller;

import com.mypetlog.common.core.api.ApiResponse;
import com.mypetlog.common.core.error.CustomException;
import com.mypetlog.common.core.error.ErrorCode;
import com.mypetlog.mypetlogapi.shop.dto.order.CreateOrderRequest;
import com.mypetlog.mypetlogapi.shop.dto.order.ShopOrderResponse;
import com.mypetlog.mypetlogapi.shop.service.ShopOrderItemService;
import com.mypetlog.mypetlogapi.shop.service.ShopOrderCancellationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.Authentication;
import com.mypetlog.mypetlogapi.shop.security.ShopOwnership;
import com.mypetlog.mypetlogapi.shop.security.ShopOrderIds;

@RestController
@RequestMapping("/api/order/items")
@Tag(name = "ShopOrderItem API", description = "장바구니 주문 관련 API (사용자용)")
@RequiredArgsConstructor
public class ShopOrderItemController {

    private final ShopOrderItemService shopOrderItemService;
    private final ShopOrderCancellationService cancellationService;
    private final ShopOwnership ownership;

    @Operation(summary = "주문 생성", description = "장바구니 기준으로 주문을 생성합니다.")
    @PostMapping("/create")
    public ShopOrderResponse createOrderFromCart(
            @RequestParam Long userId,
            @RequestBody CreateOrderRequest request, Authentication authentication
    ) {
        ownership.user(authentication,userId);
        return shopOrderItemService.createOrderFromCart(userId,request);
    }

    @PostMapping("/{orderId}/cancel")
    @Operation(summary = "주문 취소", description = "결제 전 주문은 바로 취소하고, 결제 완료 주문은 Toss 전액 취소 후 재고·쿠폰·포인트를 복원합니다. 배송 준비부터는 고객이 직접 취소할 수 없습니다.")
    public ResponseEntity<ApiResponse<String>> cancelOrder(@PathVariable String orderId, Authentication authentication) {
        Long dbOrderId=ShopOrderIds.parse(orderId);
        ownership.order(authentication,dbOrderId);
        try {
            cancellationService.cancelOrder(dbOrderId);
            return ResponseEntity.ok(ApiResponse.success("주문 취소 완료"));
        } catch (CustomException e) {
            return ResponseEntity.status(e.getErrorCode().getStatus()).body(
                    ApiResponse.error(e.getErrorCode())
            );
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(
                    ApiResponse.error(ErrorCode.UNKNOWN)
            );
        }
    }

}
