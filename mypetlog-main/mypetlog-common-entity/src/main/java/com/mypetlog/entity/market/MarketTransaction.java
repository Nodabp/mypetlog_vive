package com.mypetlog.entity.market;


import com.mypetlog.entity.base.BaseEntity;
import com.mypetlog.entity.embed.Money;
import com.mypetlog.entity.user.Users;
import lombok.*;
import jakarta.persistence.*;

@Entity
@Table(name = "market_transactions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MarketTransaction extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id", nullable = false)
    private MarketProduct product;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "buyer_id", nullable = false)
    private Users buyer;

    @Embedded
    private Money agreedPrice;

    @Enumerated(EnumType.STRING)
    @Column(length = 20, nullable = false)
    private Status status;

    @Column(length = 400)
    private String note;

    public enum Status {REQUESTED, CONFIRMED, PAID, COMPLETED, CANCELED}
}
