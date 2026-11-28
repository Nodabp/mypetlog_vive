package com.mypetlog.entity.insurance;

import com.mypetlog.entity.base.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

/** A coverage item the owner says a policy covers. Soft deleted when the owner removes it from the policy. */
@Entity
@Table(name = "pet_insurance_policy_coverages",
        uniqueConstraints = @UniqueConstraint(name = "uq_pet_policy_coverage", columnNames = {"policy_id", "coverage_item_id"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PetInsurancePolicyCoverage extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "policy_id", nullable = false)
    private PetInsurancePolicy policy;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "coverage_item_id", nullable = false)
    private CoverageItem coverageItem;
}
