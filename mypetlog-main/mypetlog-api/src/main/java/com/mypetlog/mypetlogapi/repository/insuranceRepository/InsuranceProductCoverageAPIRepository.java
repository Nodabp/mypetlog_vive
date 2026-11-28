package com.mypetlog.mypetlogapi.repository.insuranceRepository;

import com.mypetlog.entity.insurance.InsuranceProductCoverage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface InsuranceProductCoverageAPIRepository extends JpaRepository<InsuranceProductCoverage, Long> {
    @Query("select c from InsuranceProductCoverage c join fetch c.coverageItem i "
            + "where c.product.id in :productIds and c.deletedAt is null and i.deletedAt is null")
    List<InsuranceProductCoverage> findActiveByProductIds(@Param("productIds") Collection<Long> productIds);
}
