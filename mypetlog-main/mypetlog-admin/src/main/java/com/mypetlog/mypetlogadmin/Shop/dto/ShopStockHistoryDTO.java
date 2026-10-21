package com.mypetlog.mypetlogadmin.Shop.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class ShopStockHistoryDTO {
    private Long productId;
    private Integer changeQty;
    private String reason;
    private String changedByName;
    private LocalDateTime createdAt;
}
