package com.mypetlog.mypetlogapi.shop.dto.order;

import com.mypetlog.entity.embed.Address;
import com.mypetlog.mypetlogapi.shop.dto.ShopCartItemDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

@Data
public class CreateOrderRequest {

    @Schema(description = "받는이", example = "설동욱")
    private String receiverName;

    @Schema(description = "휴대폰", example = "010-1234-5678")
    private String receiverPhone;

    @Schema(description = "배송 메모", example = "부재시 문앞에 놔주세요")
    private String deliveryMemo;

    @Schema(description = "통화단위", example = "KRW")
    private String currency;

    @Schema(description = "주소 정보들")
    private Address shippingAddress;

    @Schema(description = "포인트 사용량" , example = "0")
    private Long usedPoints;

    @Schema(description = "쿠폰 이슈의 ID")
    private Long couponId;

}
