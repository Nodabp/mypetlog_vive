package com.mypetlog.mypetlogadmin.repository.insuranceRepository;

import com.mypetlog.entity.insurance.InsuranceProductTerms;
import com.mypetlog.entity.insurance.ReviewStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface InsuranceTermsAdminRepository extends JpaRepository<InsuranceProductTerms, Long> {
    @EntityGraph(attributePaths = "product")
    Page<InsuranceProductTerms> findByDeletedAtIsNullAndProductDeletedAtIsNull(Pageable pageable);

    @EntityGraph(attributePaths = "product")
    Page<InsuranceProductTerms> findByDeletedAtIsNullAndProductDeletedAtIsNullAndReviewStatus(
            ReviewStatus status, Pageable pageable);

    @EntityGraph(attributePaths = "product")
    Optional<InsuranceProductTerms> findByProductIdAndDeletedAtIsNullAndProductDeletedAtIsNull(Long productId);
}
