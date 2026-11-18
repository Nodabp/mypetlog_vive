package com.mypetlog.mypetlogapi.shop.dto.order;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class OrderAmountResponse {
    private Long orderId;
    private long totalAmount;
}
