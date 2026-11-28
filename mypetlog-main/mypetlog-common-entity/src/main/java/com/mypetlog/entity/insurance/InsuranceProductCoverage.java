package com.mypetlog.entity.insurance;

import com.mypetlog.entity.base.BaseEntity;
import com.mypetlog.entity.embed.Money;
import jakarta.persistence.*;
import lombok.*;

/** A coverage item an insurance product covers, with an optional limit. */
@Entity
@Table(name = "insurance_product_coverages",
        uniqueConstraints = @UniqueConstraint(name = "uq_product_coverage", columnNames = {"product_id", "coverage_item_id"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InsuranceProductCoverage extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private InsuranceProduct product;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "coverage_item_id", nullable = false)
    private CoverageItem coverageItem;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "amount", column = @Column(name = "limit_amount", precision = 19, scale = 4)),
            @AttributeOverride(name = "currency", column = @Column(name = "limit_currency", length = 3))
    })
    private Money limitAmount;

    @Column(length = 300)
    private String note;
}
