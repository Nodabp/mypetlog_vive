package com.mypetlog.entity.market;

import com.mypetlog.entity.base.BaseEntity;
import com.mypetlog.entity.embed.Money;
import com.mypetlog.entity.user.Users;
import lombok.*;
import jakarta.persistence.*;

@Entity
@Table(name = "market_product")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MarketProduct extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "seller_id", nullable = false)
    private Users seller;

    @Column(length = 150, nullable = false)
    private String title;

    @Column(length = 4000)
    private String description;

    @Embedded
    private Money price;

    @Column(length = 50)
    private String conditionGrade; // "NEW","LIKE_NEW","USED"

    @Enumerated(EnumType.STRING)
    @Column(length = 20, nullable = false)
    private Status status;

    @Column(length = 255)
    private String thumbnailUrl;

    public enum Status {ACTIVE, RESERVED, SOLD, HIDDEN}
}
