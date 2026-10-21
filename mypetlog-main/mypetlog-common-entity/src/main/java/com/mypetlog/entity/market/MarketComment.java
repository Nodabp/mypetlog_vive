package com.mypetlog.entity.market;


import com.mypetlog.entity.base.BaseEntity;
import com.mypetlog.entity.user.Users;
import lombok.*;
import jakarta.persistence.*;

@Entity
@Table(name = "market_comments")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MarketComment extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id", nullable = false)
    private MarketProduct product;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "author_id", nullable = false)
    private Users author;

    @Column(length = 1000, nullable = false)
    private String content;
}
