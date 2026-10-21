package com.mypetlog.mypetlogadmin.Shop.dto;

import com.mypetlog.entity.embed.Money;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CartSummaryDTO {
    private List<ShopCartItemDTO> items; // 장바구니 항목 리스트
    private int totalQuantity;           // 전체 수량
    private Money totalAmount;             // 전체 금액
}