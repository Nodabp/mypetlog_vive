package com.mypetlog.mypetlogapi.insurance.service;

import com.mypetlog.entity.insurance.ExplanationSource;
import com.mypetlog.entity.insurance.InsuranceProduct;
import com.mypetlog.entity.insurance.MatchStatus;
import com.mypetlog.entity.insurance.PetInsuranceMatch;
import com.mypetlog.entity.pet.Pet;
import com.mypetlog.mypetlogapi.insurance.engine.EngineModels.ScoredProduct;
import com.mypetlog.mypetlogapi.repository.insuranceRepository.PetInsuranceMatchAPIRepository;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/**
 * Stores what was recommended (design 5.7) in its own transaction, so a failure here never breaks the response.
 * One row per (pet, product, ruleVersion, day); a repeat request the same day updates that row.
 */
@Component
@RequiredArgsConstructor
public class RecommendationRecorder {
    private final PetInsuranceMatchAPIRepository matches;
    private final EntityManager entityManager;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(Long petId, String ruleVersion, List<ScoredProduct> products, String inputSnapshot,
                       String explanation, ExplanationSource explanationSource, String modelVersion,
                       LocalDate today) {
        for (ScoredProduct scored : products) {
            Long productId = scored.product().productId();
            PetInsuranceMatch match = matches
                    .findByPetIdAndProductIdAndRuleVersionAndMatchedDate(petId, productId, ruleVersion, today)
                    .orElseGet(() -> PetInsuranceMatch.builder()
                            .pet(entityManager.getReference(Pet.class, petId))
                            .product(entityManager.getReference(InsuranceProduct.class, productId))
                            .matchedDate(today)
                            .ruleVersion(ruleVersion)
                            .status(MatchStatus.SHOWN)
                            .build());
            match.setScore(scored.score());
            match.setReason(truncate("충족 보장 항목: " + String.join(",", scored.matchedCoverageCodes()), 400));
            match.setInputSnapshot(truncate(inputSnapshot, 4000));
            match.setExplanation(truncate(explanation, 1000));
            match.setExplanationSource(explanationSource);
            match.setModelVersion(modelVersion);
            matches.save(match);
        }
    }

    private String truncate(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }
}
