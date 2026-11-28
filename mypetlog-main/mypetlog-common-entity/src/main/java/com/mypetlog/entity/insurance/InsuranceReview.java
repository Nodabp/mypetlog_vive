package com.mypetlog.entity.insurance;

import com.mypetlog.entity.base.BaseEntity;
import com.mypetlog.entity.pet.Pet;
import com.mypetlog.entity.pet.PetBreed;
import com.mypetlog.entity.user.Users;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "insurance_reviews",
        uniqueConstraints = @UniqueConstraint(name = "uq_insurance_reviews_author_product",
                columnNames = {"author_id", "product_id"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InsuranceReview extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "author_id", nullable = false)
    private Users author;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id", nullable = false)
    private InsuranceProduct product;

    @Column(nullable = false)
    private Integer rating; // 1~5

    @Column(length = 2000)
    private String content;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pet_id")
    private Pet pet;

    /** Snapshot of the pet's breed at the time the review was written. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "breed_id")
    private PetBreed breed;

    /** Snapshot of the pet's age band at the time the review was written. */
    @Enumerated(EnumType.STRING)
    @Column(name = "age_band", nullable = false, length = 10)
    @Builder.Default
    private ReviewAgeBand ageBand = ReviewAgeBand.UNKNOWN;

    @Enumerated(EnumType.STRING)
    @Column(name = "claim_status", nullable = false, length = 10)
    @Builder.Default
    private ClaimStatus claimStatus = ClaimStatus.NONE;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "claim_coverage_item_id")
    private CoverageItem claimCoverageItem;

    @Enumerated(EnumType.STRING)
    @Column(name = "visibility", nullable = false, length = 10)
    @Builder.Default
    private ReviewVisibility visibility = ReviewVisibility.VISIBLE;
}
