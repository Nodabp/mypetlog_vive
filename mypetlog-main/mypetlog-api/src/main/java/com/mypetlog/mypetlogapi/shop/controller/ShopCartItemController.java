package com.mypetlog.mypetlogapi.shop.controller;

import com.mypetlog.common.core.api.ApiResponse;
import com.mypetlog.mypetlogapi.shop.dto.CartSummaryDTO;
import com.mypetlog.mypetlogapi.shop.dto.cart.CartReqDTO;
import com.mypetlog.mypetlogapi.shop.dto.cart.CartResDTO;
import com.mypetlog.mypetlogapi.shop.service.ShopCartItemService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/shop/cart")
@Tag(name = "ShopCartItem API", description = "장바구니 관련 API")
@RequiredArgsConstructor
public class ShopCartItemController {

    private final ShopCartItemService shopCartItemService;

    @Operation(summary = "장바구니 조회", description = "장바구니를 조회합니다.")
    @GetMapping("/{userId}")
    public ResponseEntity<ApiResponse<List<CartResDTO>>> getAllCartItems(@PathVariable Long userId) {
        return ResponseEntity.ok(ApiResponse.success(shopCartItemService.getAllCartItems(userId)));
    }

    @Operation(summary = "장바구니 수정", description = "장바구니를 수정합니다. ")
    @PutMapping
    public ResponseEntity<ApiResponse<CartResDTO>> updateCartItems(@RequestBody CartReqDTO dto) {
        return ResponseEntity.ok(ApiResponse.success(shopCartItemService.modifyCartItem(dto)));
    }

    @Operation(summary = "장바구니 삭제", description = "장바구니에서 상품을 삭제하거나 전체 삭제합니다.")
    @DeleteMapping("/{userId}/remove")
    public ResponseEntity<CartSummaryDTO> removeCartItem(
            @PathVariable Long userId,
            @RequestParam(required = false) Long productId) {

        CartSummaryDTO summary;
        if (productId != null) {
            summary = shopCartItemService.removeCartItem(userId, productId);
        } else {
            summary = shopCartItemService.clearCart(userId);
        }
        return ResponseEntity.ok(summary);
    }

    @Operation(summary = "장바구니 단건 삭제", description = "장바구니 pk를 이용한 삭제")
    @DeleteMapping("/remove")
    public ResponseEntity<ApiResponse<Void>> removeCartItemOne(
            @RequestParam(required = false) Long cartId) {
        shopCartItemService.removeCartItem(cartId);
        return ResponseEntity.ok(ApiResponse.success(null,"장바구니 단건 삭제 성공"));
    }


    @Operation(summary = "장바구니추가 2", description = "장바구니에 상품을 추가합니다. 옵션 직렬화 x")
    @PostMapping("/add")
    public ResponseEntity<ApiResponse<CartResDTO>> addCartItem2(
            @RequestBody CartReqDTO dto
    ){
        return ResponseEntity.ok(ApiResponse.success(shopCartItemService.addCartItem2(dto)));
    }

}
