package com.mypetlog.mypetlogadmin.shop.dto;

import com.mypetlog.entity.embed.Address;
import lombok.Data;

import java.util.List;

@Data
public class CreateOrderRequest {
    private String receiverName;
    private String receiverPhone;
    private Address shippingAddress;
    private String deliveryMemo;
    private String currency;

    private List<ShopCartItemDTO> cartItems;

    public class PayOrderRequest {
        private Long usePoint;
    }
}
