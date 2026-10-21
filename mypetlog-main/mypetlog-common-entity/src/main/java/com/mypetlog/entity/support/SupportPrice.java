package com.mypetlog.entity.support;


import com.mypetlog.entity.base.BaseEntity;
import com.mypetlog.entity.embed.Money;
import lombok.*;
import jakarta.persistence.*;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Table(name = "support_prices")

public class SupportPrice extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "vendor_support_id", nullable = false)
    private VendorSupport vendorSupport;

    @Embedded
    private Money price;

    @Column(length = 50)
    private String priceOption;// "소형견","중형견","대형견"

    @Column(nullable = false)
    private Boolean active;
}