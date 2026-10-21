package com.mypetlog.mypetlogadmin.Shop.dto;

import com.mypetlog.entity.embed.Address;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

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
    private Address shippingAddress;
    private String deliveryMemo;
    private List<ShopOrderItemDTO> items; // 주문 상품 리스트
}