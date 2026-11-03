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
    private final PaymentConfirmationGateway gateway;

    @com.fasterxml.jackson.annotation.JsonIgnoreProperties(ignoreUnknown = true)
    public record Confirmation(@NotBlank String paymentKey, @NotBlank String orderId, @NotNull @Positive Long amount) {}

    @PostMapping("/confirm")
    public ResponseEntity<JSONObject> confirmPayment(@Valid @RequestBody Confirmation request, Authentication authentication) throws Exception {
        Long orderId=ShopOrderIds.parse(request.orderId());
        ownership.order(authentication,orderId);
        long totalAmount=shopOrderItemService.calculateTotalAmount(orderId);
        if(totalAmount!=request.amount())throw new CustomException(ErrorCode.PAYMENT_AMOUNT_MISMATCH);
        JSONObject payload=new JSONObject();
        payload.put("paymentKey",request.paymentKey());payload.put("amount",request.amount());payload.put("orderId",request.orderId());
        var result=gateway.confirm(payload);
        if(result.status()==200){
            try {
                shopOrderItemService.approveTossPayment(request.paymentKey(),orderId);
                result.body().put("processed",confirmService.confirmPayment(request.paymentKey(),orderId));
            } catch(Exception ex){
                shopOrderItemService.cancelOrder(orderId);
                throw new IllegalStateException("결제 후 내부 처리에 실패했습니다.",ex);
            }
        }
        return ResponseEntity.status(result.status()).body(result.body());
    }

    @GetMapping("/{orderId}/amount")
    public ResponseEntity<OrderAmountResponse> getOrderAmount(@PathVariable Long orderId, Authentication authentication){
        ownership.order(authentication,orderId);
        return ResponseEntity.ok(new OrderAmountResponse(orderId,(int)shopOrderItemService.calculateTotalAmount(orderId)));
    }
}
