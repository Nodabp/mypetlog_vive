package com.mypetlog.entity.insurance;

import com.mypetlog.entity.base.BaseEntity;
import com.mypetlog.entity.embed.Money;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;

/**
 * Structured terms of an {@link InsuranceProduct}, kept in a separate table so the original product
 * columns stay untouched. One row per product; only PUBLISHED rows are used for recommendations.
 */
@Entity
@Table(name = "insurance_product_terms",
        uniqueConstraints = @UniqueConstraint(name = "uq_insurance_terms_product", columnNames = "product_id"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InsuranceProductTerms extends BaseEntity {
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private InsuranceProduct product;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private TargetSpecies targetSpecies;

    /** Inclusive join-age bounds in months; null means unbounded. */
    private Integer minJoinAgeMonths;
    private Integer maxJoinAgeMonths;
    private Integer renewalLimitAgeYears;

    /** Representative monthly premium and the basis it was calculated on (e.g. "3세 소형견 기준"). */
    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "amount", column = @Column(name = "monthly_premium_from_amount", precision = 19, scale = 4)),
            @AttributeOverride(name = "currency", column = @Column(name = "monthly_premium_from_currency", length = 3))
    })
    private Money monthlyPremiumFrom;
    @Column(length = 300)
    private String premiumBasis;

    private Integer coverageRatePercent;
    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "amount", column = @Column(name = "deductible_amount", precision = 19, scale = 4)),
            @AttributeOverride(name = "currency", column = @Column(name = "deductible_currency", length = 3))
    })
    private Money deductible;
    private Integer waitingPeriodDays;

    @Column(nullable = false, length = 500)
    private String sourceUrl;
    @Column(nullable = false)
    private LocalDate sourceCheckedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ReviewStatus reviewStatus;

    /** Model that extracted the draft; null when an admin typed the terms by hand. */
    @Column(length = 100)
    private String extractionModelVersion;
}
