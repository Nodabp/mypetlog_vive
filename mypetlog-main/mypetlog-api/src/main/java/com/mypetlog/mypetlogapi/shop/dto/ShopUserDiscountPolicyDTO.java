package com.mypetlog.mypetlogapi.shop.dto;

import com.mypetlog.common.core.error.CustomException;
import com.mypetlog.common.core.error.ErrorCode;
import com.mypetlog.entity.embed.Money;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ShopUserDiscountPolicyDTO {
    private Long id;
    private String name;
    private String discountType; // PERCENT, FIXED
    private Money discountValue;
    private LocalDateTime startAt;
    private LocalDateTime endAt;
    private Integer priority;
}
