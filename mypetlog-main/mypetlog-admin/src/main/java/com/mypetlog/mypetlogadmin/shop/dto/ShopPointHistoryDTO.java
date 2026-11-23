package com.mypetlog.mypetlogadmin.shop.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class ShopPointHistoryDTO {
    private Long id;
    private Long userId;
    private String type; // EARN, USE, EXPIRE
    private Long amount;
    private String description;
    private Long orderId;
    private LocalDateTime createdAt;
}