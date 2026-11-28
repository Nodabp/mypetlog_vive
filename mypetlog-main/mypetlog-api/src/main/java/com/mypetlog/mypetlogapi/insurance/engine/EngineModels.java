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

    /** Where a coverage need came from; HEALTH_HISTORY needs are derived from the pet's own records (opt-in). */
    public enum NeedSource { BREED, AGE, BASE, HEALTH_HISTORY }

    public record CoverageNeed(String code, CoverageImportance importance, String reason, NeedSource source) {}

    /** One health record reduced to what keyword matching needs. Never leaves the server. */
    public record HealthRecordInput(LocalDate visitDate, String text) {}

    /** A coverage item derived from health records: only the code and the latest matching visit survive matching. */
    public record HistoryTag(String coverageCode, LocalDate latestVisit) {}

    public record ScoredProduct(ProductCandidate product, int score, List<String> matchedCoverageCodes, boolean staleSource) {}

    public enum AgeBand { UNKNOWN, PUPPY, ADULT, SENIOR }

    /** @param historyTags    health-history tags that were applied (empty when the feature is off or nothing matched)
     *  @param historyCaution true when a tag is recent enough for the generic pre-existing-condition caution */
    public record EngineResult(String ruleVersion, AgeBand ageBand, List<CoverageNeed> needs, List<ScoredProduct> products,
                               List<HistoryTag> historyTags, boolean historyCaution) {
        public EngineResult(String ruleVersion, AgeBand ageBand, List<CoverageNeed> needs, List<ScoredProduct> products) {
            this(ruleVersion, ageBand, needs, products, List.of(), false);
        }
    }
}
