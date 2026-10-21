package com.mypetlog.entity.shop;


import com.mypetlog.entity.base.BaseEntity;
import lombok.*;
import jakarta.persistence.*;

@Entity
@Table(name = "shop_payment_logs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ShopPaymentLog extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", nullable = false)
    private ShopOrder order;

    @Column(length = 30, nullable = false)
    private String method; // "CARD","Toss","KAKAOPAY"

    @Column(length = 40, nullable = false)
    private String status; // "PAID","CANCEL","FAIL"

    @Column(length = 100)
    private String pgTransactionId;

    @Column(length = 400)
    private String rawPayload; // 요약/마스킹
}
