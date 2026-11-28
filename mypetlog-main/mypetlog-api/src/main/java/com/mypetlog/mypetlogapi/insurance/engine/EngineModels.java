package com.mypetlog.mypetlogapi.insurance.engine;

import com.mypetlog.entity.insurance.CoverageImportance;
import com.mypetlog.entity.insurance.TargetSpecies;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/** Plain input/output types of the rule engine; no JPA or web types, so the engine is a pure function. */
public final class EngineModels {
    private EngineModels() {}

    /** Derived pet facts. species is the pet type code (DOG, CAT, ...) or null when the breed is unknown. */
    public record PetProfile(String species, Integer ageMonths) {}

    /** A breed risk tag that makes a coverage item relevant. */
    public record BreedRisk(String coverageCode, String riskTag, CoverageImportance importance) {}

    /** A PUBLISHED product with its structured terms and the coverage codes it covers. */
    public record ProductCandidate(Long productId, String name, String providerName, TargetSpecies targetSpecies,
                                   Integer minJoinAgeMonths, Integer maxJoinAgeMonths,
                                   BigDecimal premiumAmount, String premiumCurrency, Integer coverageRatePercent,
                                   BigDecimal deductibleAmount, Integer waitingPeriodDays,
                                   String sourceUrl, LocalDate sourceCheckedAt, Set<String> coverageCodes) {}

    public record CoverageNeed(String code, CoverageImportance importance, String reason) {}

    public record ScoredProduct(ProductCandidate product, int score, List<String> matchedCoverageCodes, boolean staleSource) {}

    public enum AgeBand { UNKNOWN, PUPPY, ADULT, SENIOR }

    public record EngineResult(String ruleVersion, AgeBand ageBand, List<CoverageNeed> needs, List<ScoredProduct> products) {}
}
