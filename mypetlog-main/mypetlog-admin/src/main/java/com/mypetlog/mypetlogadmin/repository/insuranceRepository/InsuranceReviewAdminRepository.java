package com.mypetlog.mypetlogadmin.repository.insuranceRepository;

import com.mypetlog.entity.insurance.InsuranceReview;
import com.mypetlog.entity.insurance.ReviewVisibility;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface InsuranceReviewAdminRepository extends JpaRepository<InsuranceReview, Long> {
    @EntityGraph(attributePaths = {"author", "product", "breed", "claimCoverageItem"})
    Page<InsuranceReview> findByDeletedAtIsNull(Pageable pageable);

    @EntityGraph(attributePaths = {"author", "product", "breed", "claimCoverageItem"})
    Page<InsuranceReview> findByDeletedAtIsNullAndVisibility(ReviewVisibility visibility, Pageable pageable);

    Optional<InsuranceReview> findByIdAndDeletedAtIsNull(Long id);
}
