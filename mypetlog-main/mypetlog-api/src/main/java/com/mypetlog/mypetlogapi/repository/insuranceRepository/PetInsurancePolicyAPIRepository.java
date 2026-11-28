package com.mypetlog.mypetlogapi.repository.insuranceRepository;

import com.mypetlog.entity.insurance.PetInsurancePolicy;
import com.mypetlog.entity.insurance.PolicyStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PetInsurancePolicyAPIRepository extends JpaRepository<PetInsurancePolicy, Long> {
    @Query("select p from PetInsurancePolicy p left join fetch p.product "
            + "where p.pet.id = :petId and p.deletedAt is null order by p.status asc, p.startDate desc, p.id desc")
    List<PetInsurancePolicy> findAllByPetId(@Param("petId") Long petId);

    @Query("select p from PetInsurancePolicy p left join fetch p.product "
            + "where p.pet.id = :petId and p.status = :status and p.deletedAt is null order by p.id")
    List<PetInsurancePolicy> findByPetIdAndStatus(@Param("petId") Long petId, @Param("status") PolicyStatus status);

    /** Scoped to the pet so a policy id of another pet's owner can never be reached through this pet's URL. */
    @Query("select p from PetInsurancePolicy p left join fetch p.product "
            + "where p.id = :id and p.pet.id = :petId and p.deletedAt is null")
    Optional<PetInsurancePolicy> findByIdAndPetId(@Param("id") Long id, @Param("petId") Long petId);
}
