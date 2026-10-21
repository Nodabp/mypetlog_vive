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
public class OrderResponseDTO {
    private Long orderId;
    private BigDecimal totalAmount;
    private BigDecimal discountAmount;
    private Long usedPoint;
    private String currency;
    private String status;
    private String receiverName;
    private String receiverPhone;
    private String deliveryMemo;
    private Address shippingAddress;
    private List<OrderItemDTO> items;
}
