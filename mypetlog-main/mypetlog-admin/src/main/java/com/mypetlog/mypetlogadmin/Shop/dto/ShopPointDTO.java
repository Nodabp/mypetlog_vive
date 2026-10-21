package com.mypetlog.mypetlogadmin.Shop.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class ShopPointDTO {
    private Long userId;
    private Long balance;
}
