package com.mypetlog.mypetlogapi.shop.dto.order;

import com.mypetlog.entity.embed.Address;
import lombok.*;
import java.util.List;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ShopOrderDTO {
    private Long orderId;
    private Long userId;
    private String status;
    private String receiverName;
    private String receiverPhone;
    private String currency;
    private BigDecimal totalAmount;
    private LocalDateTime createdAt;
    private Address shippingAddress;
    private String deliveryMemo;
    // 배송 정보(V9). 발송 전에는 모두 null이다.
    private String courier;
    private String trackingNumber;
    private LocalDateTime shippedAt;
    private LocalDateTime deliveredAt;
    private List<ShopOrderItemDTO> items; // 주문 상품 리스트
}
