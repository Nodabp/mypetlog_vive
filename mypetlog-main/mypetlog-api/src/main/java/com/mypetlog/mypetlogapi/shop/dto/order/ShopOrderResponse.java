package com.mypetlog.mypetlogapi.shop.dto.order;

import com.mypetlog.entity.embed.Address;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ShopOrderResponse {

    private Long orderId;
    private BigDecimal totalAmount;     // 최종 결제 금액
    private BigDecimal originalAmount;  // 할인 전 금액
    private BigDecimal totalDiscount;   // 총 할인 금액
    private Long usedPoint;             // 사용 포인트
    private String currency;
    private String status;

    private String receiverName;
    private String receiverPhone;
    private Address shippingAddress;
    private String deliveryMemo;

    private String couponName;          // 적용 쿠폰명 (없으면 null)

    private List<ShopOrderItemDetailDTO> items;
}

