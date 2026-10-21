package com.mypetlog.mypetlogadmin.Shop.dto;


import com.mypetlog.entity.embed.Money;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ShopUserCouponDTO {
    private Long id;
    private String name;
    private String code;
    private String discountType;
    private Money discountValue;
    private Long minOrderAmount;
    private LocalDateTime validFrom;
    private LocalDateTime validTo;
    private Boolean used;
}

