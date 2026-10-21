package com.mypetlog.mypetlogapi.shop.dto.cart;


import com.mypetlog.entity.embed.Money;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ShopProductOptionDTO {

    private String optionId; // 옵션 아이디
    private boolean active; // 활성화 여부
    private String optionName; // 옵션의 이름
    private Money price; // 가격들
    private Integer stock; // 옵션의 수량정보
    private Long fkProductId; // 부모확인용
}
