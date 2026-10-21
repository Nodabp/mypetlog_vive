package com.mypetlog.mypetlogapi.shop.dto;

import com.mypetlog.entity.embed.Money;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ShopCartItemDTO {
    private Long id;
    private Long productId;
    private String productName;
    private int quantity;
    private int stock;
    private Money price;
    private Object optionJsonSnapshot;
}

