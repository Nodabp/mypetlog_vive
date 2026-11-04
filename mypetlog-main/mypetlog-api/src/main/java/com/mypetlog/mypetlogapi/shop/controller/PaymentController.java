package com.mypetlog.mypetlogapi.shop.controller;

import com.mypetlog.common.core.error.*;
import com.mypetlog.mypetlogapi.shop.dto.order.OrderAmountResponse;
import com.mypetlog.mypetlogapi.shop.service.*;
import com.mypetlog.mypetlogapi.shop.security.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import net.minidev.json.JSONObject;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/payment")
@RequiredArgsConstructor
public class PaymentController {
    private final TossConfirmService confirmService;
    private final ShopOrderItemService shopOrderItemService;
    private final ShopOwnership ownership;

    @com.fasterxml.jackson.annotation.JsonIgnoreProperties(ignoreUnknown = true)
    public record Confirmation(@NotBlank @Size(max=100) String paymentKey, @NotBlank @Size(max=64) String orderId, @NotNull @Positive Long amount) {}

    @PostMapping("/confirm")
    public ResponseEntity<JSONObject> confirmPayment(@Valid @RequestBody Confirmation request, Authentication authentication) throws Exception {
        Long orderId=ShopOrderIds.parse(request.orderId());
        ownership.order(authentication,orderId);
        long totalAmount=shopOrderItemService.calculateTotalAmount(orderId);
        if(totalAmount!=request.amount())throw new CustomException(ErrorCode.PAYMENT_AMOUNT_MISMATCH);
        var result=confirmService.confirmPayment(request.paymentKey(),request.orderId(),request.amount());
        return ResponseEntity.status(result.status()).body(result.body());
    }

    @GetMapping("/{orderId}/amount")
    public ResponseEntity<OrderAmountResponse> getOrderAmount(@PathVariable Long orderId, Authentication authentication){
        ownership.order(authentication,orderId);
        return ResponseEntity.ok(new OrderAmountResponse(orderId,shopOrderItemService.calculateTotalAmount(orderId)));
    }

    @GetMapping("/{orderId}/status")
    public PaymentApprovalLedger.Progress progress(@PathVariable String orderId,Authentication authentication) {
        Long id=ShopOrderIds.parse(orderId);ownership.order(authentication,id);
        return confirmService.progress(id);
    }

    @PostMapping("/{orderId}/reconcile")
    public ResponseEntity<JSONObject> reconcile(@PathVariable String orderId,Authentication authentication) {
        Long id=ShopOrderIds.parse(orderId);ownership.order(authentication,id);
        var result=confirmService.reconcile(id);
        return ResponseEntity.status(result.status()).body(result.body());
    }
}
