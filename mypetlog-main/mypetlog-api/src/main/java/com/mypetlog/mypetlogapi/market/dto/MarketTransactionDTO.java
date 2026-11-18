package com.mypetlog.mypetlogapi.market.dto;

import lombok.*;
import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MarketTransactionDTO {
    private Long transactionId;
    private Long productId;
    private String productTitle;
    private String productStatus;
    private Long sellerId;
    private String sellerName;
    private Long buyerId;
    private String buyerName;
    private BigDecimal agreedPrice;
    private String status; // REQUESTED, CONFIRMED, PAID, COMPLETED, CANCELED
    private String note;
}
