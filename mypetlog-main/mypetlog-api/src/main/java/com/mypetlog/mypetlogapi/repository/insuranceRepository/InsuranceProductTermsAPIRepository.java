package com.mypetlog.mypetlogapi.repository.insuranceRepository;

import com.mypetlog.entity.insurance.InsuranceProductTerms;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface InsuranceProductTermsAPIRepository extends JpaRepository<InsuranceProductTerms, Long> {
    /** Only PUBLISHED terms of active, non-deleted products are visible to customers. */
    @Query("select t from InsuranceProductTerms t join fetch t.product p "
            + "where t.reviewStatus = com.mypetlog.entity.insurance.ReviewStatus.PUBLISHED "
            + "and t.deletedAt is null and p.active = true and p.deletedAt is null order by p.id")
    List<InsuranceProductTerms> findPublishedForCustomers();

    /** Terms of the given products whatever their review status: a registered policy keeps its waiting period. */
    @Query("select t from InsuranceProductTerms t where t.product.id in :productIds and t.deletedAt is null")
    List<InsuranceProductTerms> findByProductIds(@org.springframework.data.repository.query.Param("productIds") java.util.Collection<Long> productIds);
}
