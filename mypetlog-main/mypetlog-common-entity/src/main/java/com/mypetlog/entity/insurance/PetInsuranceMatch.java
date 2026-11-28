package com.mypetlog.entity.insurance;


import com.mypetlog.entity.base.BaseEntity;
import com.mypetlog.entity.pet.Pet;
import lombok.*;
import jakarta.persistence.*;

import java.time.LocalDate;

@Entity
@Table(name = "pet_insurance_matches",
        uniqueConstraints = @UniqueConstraint(name = "uq_pet_insurance_match",
                columnNames = {"pet_id", "product_id", "rule_version", "matched_date"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PetInsuranceMatch extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pet_id", nullable = false)
    private Pet pet;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id", nullable = false)
    private InsuranceProduct product;

    @Column(nullable = false)
    private LocalDate matchedDate;
    @Column(length = 400)
    private String reason; // 매칭 사유

    // Recommendation result details. All nullable so rows written before the rule engine stay valid.
    private Integer score;
    @Column(length = 20)
    private String ruleVersion;
    @Column(length = 100)
    private String modelVersion;
    /** Derived, non-identifying input of the recommendation (JSON text). */
    @Column(length = 4000)
    private String inputSnapshot;
    @Column(length = 1000)
    private String explanation;
    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    private ExplanationSource explanationSource;
    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    private MatchStatus status;
}