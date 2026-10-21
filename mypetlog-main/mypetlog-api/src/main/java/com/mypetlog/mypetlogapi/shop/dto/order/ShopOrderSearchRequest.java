package com.mypetlog.mypetlogapi.shop.dto.order;

import com.mypetlog.common.core.commonDTO.SearchRequest;
import lombok.*;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ShopOrderSearchRequest extends SearchRequest {
    private String status;
    private String receiverName;
    private String receiverPhone;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime startCreatedAt;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime endCreatedAt;
}