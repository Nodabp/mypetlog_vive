package com.mypetlog.mypetlogapi.insurance.service;

import com.mypetlog.ai.ExplanationRequest;
import com.mypetlog.ai.ExplanationRequest.AgeBand;
import com.mypetlog.ai.ExplanationRequest.Species;
import com.mypetlog.mypetlogapi.insurance.engine.EngineModels.EngineResult;

import java.util.List;
import java.util.Map;

/**
 * Builds the LLM input from the rule engine result and optional numeric-only same-breed review aggregates.
 * Only derived facts go out: species, breed name, age band, coverage needs, candidate product names with scores,
 * and optional numeric review aggregates. The pet's name, photo, chip number, owner, health records and review
 * free-text content have no place in {@link ExplanationRequest}, so they cannot be sent by mistake.
 */
final class ExplanationRequests {
    private ExplanationRequests() {}

    /**
     * @param historyWindowMonths  look-back window of the history rules, written into the derived summary
     * @param recentCutoff         visits on or after this date count as recent (caution); null when no history applies
     * @param sameBreedReviewStats numeric-only same-breed review aggregates (optional, empty when none)
     * @param coverageGap          status per needed coverage against the owner's ACTIVE policies (empty without one); coverage names and flags only
     */
    static ExplanationRequest from(String speciesCode, String breedName, EngineResult result, Map<String, String> coverageNames,
                                   int historyWindowMonths, java.time.LocalDate recentCutoff,
                                   List<ExplanationRequest.ProductReviewStats> sameBreedReviewStats,
                                   List<ExplanationRequest.CoverageGapItem> coverageGap) {
        return new ExplanationRequest(
                new ExplanationRequest.PetProfile(species(speciesCode), breedName, ageBand(result)),
                result.needs().stream().map(n -> new ExplanationRequest.CoverageNeed(n.code(),
                        coverageNames.getOrDefault(n.code(), n.code()), n.importance().name(), n.reason())).toList(),
                result.products().stream().map(s -> new ExplanationRequest.ProductCandidate(
                        s.product().name(), s.score(), List.copyOf(s.matchedCoverageCodes()))).toList(),
                result.historyTags().stream().map(t -> new ExplanationRequest.HealthHistoryTag(
                        coverageNames.getOrDefault(t.coverageCode(), t.coverageCode()), historyWindowMonths,
                        recentCutoff != null && !t.latestVisit().isBefore(recentCutoff))).toList(),
                sameBreedReviewStats == null ? List.of() : sameBreedReviewStats,
                coverageGap == null ? List.of() : coverageGap);
    }

    private static Species species(String code) {
        if ("DOG".equals(code)) return Species.DOG;
        if ("CAT".equals(code)) return Species.CAT;
        return Species.OTHER;
    }

    private static AgeBand ageBand(EngineResult result) {
        return switch (result.ageBand()) {
            case PUPPY -> AgeBand.YOUNG;
            case ADULT -> AgeBand.ADULT;
            case SENIOR -> AgeBand.SENIOR;
            case UNKNOWN -> AgeBand.UNKNOWN;
        };
    }
}
