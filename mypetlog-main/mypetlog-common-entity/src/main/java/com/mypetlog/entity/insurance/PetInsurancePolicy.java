package com.mypetlog.entity.insurance;

import com.mypetlog.entity.base.BaseEntity;
import com.mypetlog.entity.pet.Pet;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;

/**
 * Insurance the owner says a pet already has. Either {@link #product} points to a registered product, or the owner typed
 * {@link #insurerName}/{@link #productName}. The typed names are owner-only data: they are never sent to the LLM.
 */
@Entity
@Table(name = "pet_insurance_policies")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PetInsurancePolicy extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pet_id", nullable = false)
    private Pet pet;

    /** Registered product, or null for a free-form policy. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id")
    private InsuranceProduct product;

    @Column(length = 100)
    private String insurerName;

    @Column(length = 100)
    private String productName;

    @Column(nullable = false)
    private LocalDate startDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    @Builder.Default
    private PolicyStatus status = PolicyStatus.ACTIVE;

    private LocalDate endedOn;
}
