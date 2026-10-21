package com.mypetlog.mypetlogapi.shop.dto.order;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ConfirmRequest {
    private String paymentKey;
    private Long orderId;
}
