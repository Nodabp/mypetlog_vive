package com.mypetlog.mypetlogapi.shop.controller;

import com.mypetlog.common.core.error.CustomException;
import com.mypetlog.common.core.error.ErrorCode;
import com.mypetlog.mypetlogapi.shop.dto.order.OrderAmountResponse;
import com.mypetlog.mypetlogapi.shop.service.ShopOrderItemService;
import com.mypetlog.mypetlogapi.shop.service.TossConfirmService;
import com.mypetlog.mypetlogapi.repository.shopRepository.ShopOrderAPIRepository;
import lombok.RequiredArgsConstructor;
import net.minidev.json.JSONObject;
import net.minidev.json.parser.JSONParser;
import net.minidev.json.parser.ParseException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

@RestController
@RequestMapping("/api/payment")
@RequiredArgsConstructor
public class PaymentController {

    private final TossConfirmService confirmService;
    private final ShopOrderAPIRepository shopOrderRepository;
    private final ShopOrderItemService shopOrderItemService;

    @Value("${com.mypetlog.widgetSecretKey}")
    private String tossSecretKey;

    @PostMapping("/confirm")
    public ResponseEntity<JSONObject> confirmPayment(@RequestBody String jsonBody) throws Exception {
        JSONParser parser = new JSONParser();
        JSONObject requestData;
        try {
            requestData = (JSONObject) parser.parse(jsonBody);
        } catch (ParseException e) {
            throw new RuntimeException("JSON 파싱 실패", e);
        }

        String paymentKey = (String) requestData.get("paymentKey");
        Long tossAmount;
        String tossOrderId;

        try {
            tossOrderId = requestData.get("orderId").toString();
            tossAmount = Long.parseLong(requestData.get("amount").toString());
        } catch (NumberFormatException e) {
            throw new RuntimeException("orderId 또는 amount 형식이 올바르지 않습니다.", e);
        }

        // Toss orderId 파싱
        Long orderId = parseOrderId(tossOrderId);

        // 총 주문 금액 확인
        long totalAmount = shopOrderItemService.calculateTotalAmount(orderId);
        if (totalAmount != tossAmount) {
            throw new CustomException(ErrorCode.PAYMENT_AMOUNT_MISMATCH);
        }

        // Toss API 승인 요청
        JSONObject obj = new JSONObject();
        obj.put("paymentKey", paymentKey);
        obj.put("amount", tossAmount);
        obj.put("orderId", tossOrderId);

        String auth = "Basic " + Base64.getEncoder()
                .encodeToString((tossSecretKey + ":").getBytes(StandardCharsets.UTF_8));

        URL url = new URL("https://api.tosspayments.com/v1/payments/confirm");
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setRequestProperty("Authorization", auth);
        connection.setRequestProperty("Content-Type", "application/json");
        connection.setRequestMethod("POST");
        connection.setDoOutput(true);

        try (OutputStream os = connection.getOutputStream()) {
            os.write(obj.toJSONString().getBytes(StandardCharsets.UTF_8));
        }

        int code = connection.getResponseCode();
        boolean success = code == 200;

        try (InputStream responseStream = success ? connection.getInputStream() : connection.getErrorStream();
             Reader reader = new InputStreamReader(responseStream, StandardCharsets.UTF_8)) {

            JSONObject responseJson = (JSONObject) parser.parse(reader);

            if (success) {
                try {
                    shopOrderItemService.approveTossPayment(paymentKey, orderId);
                    boolean processed = confirmService.confirmPayment(paymentKey, orderId);
                    responseJson.put("processed", processed);
                } catch (Exception ex) {
                    shopOrderItemService.cancelOrder(orderId);
                    throw new RuntimeException("결제 승인 후 내부 처리 중 오류 발생, 환불 처리됨", ex);
                }
            }


            return ResponseEntity.status(code).body(responseJson);
        }
    }

    @GetMapping("/{orderId}/amount")
    public ResponseEntity<OrderAmountResponse> getOrderAmount(@PathVariable Long orderId) {
        long totalAmount = shopOrderItemService.calculateTotalAmount(orderId);
        return ResponseEntity.ok(new OrderAmountResponse(orderId, (int) totalAmount));
    }

    private Long parseOrderId(String orderIdStr) {
        try {
            String[] parts = orderIdStr.split("_");
            return Long.parseLong(parts[0]);
        } catch (Exception e) {
            throw new RuntimeException("orderId 형식이 올바르지 않습니다. orderId=" + orderIdStr, e);
        }
    }
}
