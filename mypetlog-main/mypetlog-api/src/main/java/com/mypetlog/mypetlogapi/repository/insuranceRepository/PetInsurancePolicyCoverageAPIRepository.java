package com.mypetlog.mypetlogapi.repository.insuranceRepository;

import com.mypetlog.entity.insurance.PetInsurancePolicyCoverage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface PetInsurancePolicyCoverageAPIRepository extends JpaRepository<PetInsurancePolicyCoverage, Long> {
    @Query("select c from PetInsurancePolicyCoverage c join fetch c.coverageItem i "
            + "where c.policy.id in :policyIds and c.deletedAt is null and i.deletedAt is null order by i.id")
    List<PetInsurancePolicyCoverage> findActiveByPolicyIds(@Param("policyIds") Collection<Long> policyIds);

    /** Includes soft-deleted rows so a removed item that is added again is restored instead of violating the unique key. */
    @Query("select c from PetInsurancePolicyCoverage c join fetch c.coverageItem where c.policy.id = :policyId")
    List<PetInsurancePolicyCoverage> findAllByPolicyId(@Param("policyId") Long policyId);
}
