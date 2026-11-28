package com.mypetlog.mypetlogapi.insurance.service;

import com.mypetlog.ai.ExplanationRequest;
import com.mypetlog.ai.ExplanationRequest.AgeBand;
import com.mypetlog.ai.ExplanationRequest.Species;
import com.mypetlog.mypetlogapi.insurance.engine.EngineModels.EngineResult;

import java.util.List;
import java.util.Map;

/**
 * Builds the LLM input from the rule engine result. Only derived facts go out: species, breed name, age band,
 * coverage needs and candidate product names with scores. The pet's name, photo, chip number, owner and health
 * records have no place in {@link ExplanationRequest}, so they cannot be sent by mistake.
 */
final class ExplanationRequests {
    private ExplanationRequests() {}

    /**
     * @param historyWindowMonths   look-back window of the history rules, written into the derived summary
     * @param recentCutoff          visits on or after this date count as recent (caution); null when no history applies
     */
    static ExplanationRequest from(String speciesCode, String breedName, EngineResult result, Map<String, String> coverageNames,
                                   int historyWindowMonths, java.time.LocalDate recentCutoff) {
        return new ExplanationRequest(
                new ExplanationRequest.PetProfile(species(speciesCode), breedName, ageBand(result)),
                result.needs().stream().map(n -> new ExplanationRequest.CoverageNeed(n.code(),
                        coverageNames.getOrDefault(n.code(), n.code()), n.importance().name(), n.reason())).toList(),
                result.products().stream().map(s -> new ExplanationRequest.ProductCandidate(
                        s.product().name(), s.score(), List.copyOf(s.matchedCoverageCodes()))).toList(),
                result.historyTags().stream().map(t -> new ExplanationRequest.HealthHistoryTag(
                        coverageNames.getOrDefault(t.coverageCode(), t.coverageCode()), historyWindowMonths,
                        recentCutoff != null && !t.latestVisit().isBefore(recentCutoff))).toList());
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
