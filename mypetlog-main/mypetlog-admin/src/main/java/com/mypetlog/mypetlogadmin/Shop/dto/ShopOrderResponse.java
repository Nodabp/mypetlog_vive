package com.mypetlog.mypetlogadmin.Shop.dto;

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
    private BigDecimal totalAmount;
    private String currency;
    private String status;
    private String receiverName;
    private String receiverPhone;
    private Address shippingAddress;
    private String deliveryMemo;
    private List<ShopOrderItemDTO> items;
}
