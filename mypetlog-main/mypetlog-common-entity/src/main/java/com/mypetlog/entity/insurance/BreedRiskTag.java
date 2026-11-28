package com.mypetlog.entity.insurance;

import com.mypetlog.entity.base.BaseEntity;
import com.mypetlog.entity.pet.PetBreed;
import jakarta.persistence.*;
import lombok.*;

/** Links a breed to a risk tag and the coverage item that tag makes relevant, with its evidence. */
@Entity
@Table(name = "breed_risk_tags",
        uniqueConstraints = @UniqueConstraint(name = "uq_breed_risk_tag",
                columnNames = {"breed_id", "risk_tag", "coverage_item_id"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BreedRiskTag extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "breed_id", nullable = false)
    private PetBreed breed;

    @Column(nullable = false, length = 50)
    private String riskTag;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "coverage_item_id", nullable = false)
    private CoverageItem coverageItem;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private CoverageImportance importance;

    @Column(length = 300)
    private String sourceNote;
    @Column(length = 500)
    private String sourceUrl;
}
