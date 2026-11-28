package com.mypetlog.mypetlogapi.repository.insuranceRepository;

import com.mypetlog.entity.insurance.PetInsuranceMatch;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Optional;

public interface PetInsuranceMatchAPIRepository extends JpaRepository<PetInsuranceMatch, Long> {
    Optional<PetInsuranceMatch> findByPetIdAndProductIdAndRuleVersionAndMatchedDate(
            Long petId, Long productId, String ruleVersion, LocalDate matchedDate);
}
