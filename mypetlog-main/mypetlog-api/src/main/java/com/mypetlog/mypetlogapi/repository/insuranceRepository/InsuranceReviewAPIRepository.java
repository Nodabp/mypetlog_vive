package com.mypetlog.mypetlogapi.repository.insuranceRepository;

import com.mypetlog.entity.insurance.ClaimStatus;
import com.mypetlog.entity.insurance.InsuranceReview;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface InsuranceReviewAPIRepository extends JpaRepository<InsuranceReview, Long> {

    boolean existsByAuthorIdAndProductId(Long authorId, Long productId);

    @EntityGraph(attributePaths = {"author", "breed", "claimCoverageItem"})
    @Query(value = "select r from InsuranceReview r left join r.breed b "
            + "where r.product.id = :productId "
            + "and r.visibility = com.mypetlog.entity.insurance.ReviewVisibility.VISIBLE "
            + "and r.deletedAt is null "
            + "and (:breedId is null or b.id = :breedId) "
            + "order by r.createdAt desc, r.id desc",
            countQuery = "select count(r) from InsuranceReview r left join r.breed b "
                    + "where r.product.id = :productId "
                    + "and r.visibility = com.mypetlog.entity.insurance.ReviewVisibility.VISIBLE "
                    + "and r.deletedAt is null "
                    + "and (:breedId is null or b.id = :breedId)")
    Page<InsuranceReview> findVisibleByProductAndBreed(@Param("productId") Long productId,
                                                       @Param("breedId") Long breedId,
                                                       Pageable pageable);

    interface RatingAggregate {
        long getTotalCount();
        Double getAverageRating();
    }

    @Query("select count(r) as totalCount, avg(r.rating) as averageRating "
            + "from InsuranceReview r left join r.breed b "
            + "where r.product.id = :productId "
            + "and r.visibility = com.mypetlog.entity.insurance.ReviewVisibility.VISIBLE "
            + "and r.deletedAt is null "
            + "and (:breedId is null or b.id = :breedId)")
    RatingAggregate aggregateRating(@Param("productId") Long productId, @Param("breedId") Long breedId);

    interface ClaimStatusCount {
        ClaimStatus getClaimStatus();
        long getReviewCount();
    }

    @Query("select r.claimStatus as claimStatus, count(r) as reviewCount "
            + "from InsuranceReview r left join r.breed b "
            + "where r.product.id = :productId "
            + "and r.visibility = com.mypetlog.entity.insurance.ReviewVisibility.VISIBLE "
            + "and r.deletedAt is null "
            + "and (:breedId is null or b.id = :breedId) "
            + "group by r.claimStatus")
    List<ClaimStatusCount> countByClaimStatus(@Param("productId") Long productId, @Param("breedId") Long breedId);

    interface CoveragePaidCount {
        Long getCoverageItemId();
        String getCoverageCode();
        String getCoverageName();
        long getPaidCount();
    }

    /** Counts visible reviews with PAID or PARTIAL claim status per coverage item. */
    @Query("select ci.id as coverageItemId, ci.code as coverageCode, ci.name as coverageName, count(r) as paidCount "
            + "from InsuranceReview r join r.claimCoverageItem ci left join r.breed b "
            + "where r.product.id = :productId "
            + "and r.visibility = com.mypetlog.entity.insurance.ReviewVisibility.VISIBLE "
            + "and r.deletedAt is null "
            + "and ci.deletedAt is null "
            + "and r.claimStatus in (com.mypetlog.entity.insurance.ClaimStatus.PAID, com.mypetlog.entity.insurance.ClaimStatus.PARTIAL) "
            + "and (:breedId is null or b.id = :breedId) "
            + "group by ci.id, ci.code, ci.name "
            + "order by count(r) desc, ci.code asc")
    List<CoveragePaidCount> countPaidByCoverageItem(@Param("productId") Long productId, @Param("breedId") Long breedId);

    interface ProductBreedAggregate {
        Long getProductId();
        long getReviewCount();
        Double getAverageRating();
        long getPaidCount();
        long getPartialCount();
        long getDeniedCount();
    }

    /** Numeric-only aggregates for recommendation explanation input; review content is never fetched here. */
    @Query("select r.product.id as productId, "
            + "count(r) as reviewCount, "
            + "avg(r.rating) as averageRating, "
            + "sum(case when r.claimStatus = com.mypetlog.entity.insurance.ClaimStatus.PAID then 1L else 0L end) as paidCount, "
            + "sum(case when r.claimStatus = com.mypetlog.entity.insurance.ClaimStatus.PARTIAL then 1L else 0L end) as partialCount, "
            + "sum(case when r.claimStatus = com.mypetlog.entity.insurance.ClaimStatus.DENIED then 1L else 0L end) as deniedCount "
            + "from InsuranceReview r "
            + "where r.product.id in :productIds "
            + "and r.breed.id = :breedId "
            + "and r.visibility = com.mypetlog.entity.insurance.ReviewVisibility.VISIBLE "
            + "and r.deletedAt is null "
            + "group by r.product.id")
    List<ProductBreedAggregate> aggregateByProductsAndBreed(@Param("productIds") Collection<Long> productIds,
                                                          @Param("breedId") Long breedId);
}
