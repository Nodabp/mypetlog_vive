package com.mypetlog.mypetlogadmin.repository.insuranceRepository;

import com.mypetlog.entity.insurance.InsuranceProductCoverage;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface InsuranceCoverageAdminRepository extends JpaRepository<InsuranceProductCoverage, Long> {
    @EntityGraph(attributePaths = "coverageItem")
    List<InsuranceProductCoverage> findByProductIdOrderByCoverageItemIdAsc(Long productId);
}
