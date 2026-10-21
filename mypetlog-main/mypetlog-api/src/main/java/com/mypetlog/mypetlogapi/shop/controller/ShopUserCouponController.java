package com.mypetlog.mypetlogapi.shop.controller;

import com.mypetlog.mypetlogapi.shop.dto.ShopUserCouponDTO;
import com.mypetlog.mypetlogapi.shop.dto.ShopUserDiscountPolicyDTO;
import com.mypetlog.mypetlogapi.shop.service.ShopUserCouponService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/user/coupons")
@RequiredArgsConstructor
@Tag(name = "ShopCoupon API", description = "상품 쿠폰 관련 API")
public class ShopUserCouponController {

    private final ShopUserCouponService couponService;

    @Operation(summary = "사용자 쿠폰 조회", description = "사용자가 사용 가능한 쿠폰 목록을 조회합니다.")
    @GetMapping("/available")
    public List<ShopUserCouponDTO> getAvailableCoupons(@RequestParam Long userId) {
        return couponService.getAvailableCoupons(userId);
    }

    @Operation(summary = "쿠폰 적용", description = "사용자가 주문에 쿠폰을 적용합니다.")
    @PostMapping("/{couponIssueId}/apply")
    public void applyCoupon(@RequestParam Long userId,
                            @PathVariable Long couponIssueId,
                            @RequestParam Long orderId) {
        couponService.applyCouponToOrder(userId, couponIssueId, orderId);
    }

    @Operation(summary = "활성 할인 정책 조회", description = "현재 유효한 할인 정책 목록을 조회합니다.")
    @GetMapping("/discounts")
    public List<ShopUserDiscountPolicyDTO> getActiveDiscounts() {
        return couponService.getActiveDiscountPolicies();
    }
}
