package com.mypetlog.mypetlogadmin.shop.dto;

import com.mypetlog.entity.embed.Money;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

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
    private Money price; // BigDecimal + currency 포함
    // private ShopProductOption option; // 옵션 필요 시 확장
}

