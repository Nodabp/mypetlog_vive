package com.mypetlog.mypetlogapi.insurance.engine;

import com.mypetlog.entity.insurance.CoverageImportance;
import com.mypetlog.entity.insurance.TargetSpecies;
import com.mypetlog.mypetlogapi.insurance.engine.EngineModels.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * Deterministic, information-only recommendation rules (design sections 5.1-5.4).
 * Pure function of (pet facts, risk tags, candidate products, rule values, today): no I/O, no randomness,
 * stable ordering. The same input and the same rule version always give the same result.
 */
public final class RecommendationEngine {

    public EngineResult recommend(PetProfile pet, List<BreedRisk> breedRisks, List<ProductCandidate> candidates,
                                  RuleSet rules, LocalDate today) {
        return recommend(pet, breedRisks, candidates, rules, today, List.of());
    }

    /** @param history tags derived by {@link HealthHistoryMatcher}; empty means the feature is off or nothing matched */
    public EngineResult recommend(PetProfile pet, List<BreedRisk> breedRisks, List<ProductCandidate> candidates,
                                  RuleSet rules, LocalDate today, List<HistoryTag> history) {
        AgeBand band = ageBand(pet, rules);
        List<HistoryTag> tags = history.stream().sorted(Comparator.comparing(HistoryTag::coverageCode)).toList();
        List<CoverageNeed> needs = deriveNeeds(pet, band, breedRisks, tags, rules);
        List<ScoredProduct> products = rank(pet, needs, candidates, rules, today);
        return new EngineResult(rules.version(), band, needs, products, tags, isRecent(tags, rules, today));
    }

    /** The generic pre-existing-condition caution applies when any applied tag has a visit in the recent window. */
    private boolean isRecent(List<HistoryTag> tags, RuleSet rules, LocalDate today) {
        if (tags.isEmpty()) return false;
        LocalDate since = today.minusMonths(rules.integer("HISTORY.RECENT_MONTHS"));
        return tags.stream().anyMatch(t -> !t.latestVisit().isBefore(since));
    }

    AgeBand ageBand(PetProfile pet, RuleSet rules) {
        if (pet.ageMonths() == null) return AgeBand.UNKNOWN;
        if (pet.ageMonths() <= rules.integer("NEED.PUPPY.MAX_MONTHS")) return AgeBand.PUPPY;
        Integer seniorYears = seniorYears(pet.species(), rules);
        if (seniorYears != null && pet.ageMonths() >= seniorYears * 12) return AgeBand.SENIOR;
        return AgeBand.ADULT;
    }

    private Integer seniorYears(String species, RuleSet rules) {
        if ("DOG".equals(species)) return rules.integer("NEED.SENIOR.MIN_YEARS.DOG");
        if ("CAT".equals(species)) return rules.integer("NEED.SENIOR.MIN_YEARS.CAT");
        return null;
    }

    /** Step 2: needed coverage items. The strongest importance wins; on a tie the more specific source (breed, age, base) wins. */
    List<CoverageNeed> deriveNeeds(PetProfile pet, AgeBand band, List<BreedRisk> breedRisks, RuleSet rules) {
        return deriveNeeds(pet, band, breedRisks, List.of(), rules);
    }

    List<CoverageNeed> deriveNeeds(PetProfile pet, AgeBand band, List<BreedRisk> breedRisks, List<HistoryTag> history,
                                   RuleSet rules) {
        Map<String, CoverageNeed> byCode = new HashMap<>();

        // Most specific first so it wins ties; risks are sorted so the winner never depends on input order.
        breedRisks.stream()
                .sorted(Comparator.comparing(BreedRisk::coverageCode).thenComparing(BreedRisk::riskTag))
                .forEach(risk -> merge(byCode, new CoverageNeed(risk.coverageCode(), risk.importance(), "품종 위험 태그: " + risk.riskTag(), NeedSource.BREED)));

        if (band == AgeBand.PUPPY) {
            String reason = "어린 개체(" + rules.integer("NEED.PUPPY.MAX_MONTHS") + "개월 이하)";
            rules.codes("NEED.PUPPY.CODES").forEach(code ->
                    merge(byCode, new CoverageNeed(code, rules.importance("NEED.PUPPY.IMPORTANCE"), reason, NeedSource.AGE)));
        } else if (band == AgeBand.SENIOR) {
            String reason = "노령(만 " + seniorYears(pet.species(), rules) + "세 이상)";
            rules.codes("NEED.SENIOR.CODES").forEach(code ->
                    merge(byCode, new CoverageNeed(code, rules.importance("NEED.SENIOR.IMPORTANCE"), reason, NeedSource.AGE)));
        }

        rules.codes("NEED.BASE.CODES").forEach(code ->
                merge(byCode, new CoverageNeed(code, rules.importance("NEED.BASE.IMPORTANCE"), "기본 보장 항목", NeedSource.BASE)));

        // The pet's own records are the most specific source: they win ties, never lower an importance,
        // and keep the other reason so the same code is never listed twice.
        if (!history.isEmpty()) {
            CoverageImportance boost = rules.importance("HISTORY.IMPORTANCE");
            String reason = "최근 " + rules.integer("HISTORY.LOOKBACK_MONTHS") + "개월 진료 기록 반영";
            for (HistoryTag tag : history) {
                CoverageNeed current = byCode.get(tag.coverageCode());
                CoverageImportance importance = current != null && current.importance().rank() > boost.rank()
                        ? current.importance() : boost;
                String merged = current == null || current.source() == NeedSource.BASE ? reason : current.reason() + " · " + reason;
                byCode.put(tag.coverageCode(), new CoverageNeed(tag.coverageCode(), importance, merged, NeedSource.HEALTH_HISTORY));
            }
        }

        return byCode.values().stream()
                .sorted(Comparator.comparingInt((CoverageNeed n) -> n.importance().rank()).reversed()
                        .thenComparing(CoverageNeed::code))
                .toList();
    }

    private void merge(Map<String, CoverageNeed> byCode, CoverageNeed candidate) {
        CoverageNeed current = byCode.get(candidate.code());
        if (current == null || candidate.importance().rank() > current.importance().rank()) {
            byCode.put(candidate.code(), candidate);
        }
    }

    /** Steps 3-4: filter by species and join age, then score and order. */
    List<ScoredProduct> rank(PetProfile pet, List<CoverageNeed> needs, List<ProductCandidate> candidates,
                             RuleSet rules, LocalDate today) {
        int staleDays = rules.integer("SOURCE.STALE_DAYS");
        int max = rules.integer("RESULT.MAX_PRODUCTS");
        return candidates.stream()
                .filter(p -> acceptsSpecies(p.targetSpecies(), pet.species()))
                .filter(p -> acceptsAge(p, pet.ageMonths()))
                .map(p -> score(p, needs, rules, today, staleDays))
                .sorted(Comparator.comparingInt(ScoredProduct::score).reversed()
                        .thenComparing(Comparator.comparingInt((ScoredProduct s) -> s.matchedCoverageCodes().size()).reversed())
                        .thenComparing(s -> s.product().productId()))
                .limit(max)
                .toList();
    }

    /** Unknown species (no breed) only matches products that accept both; species other than dog/cat match nothing. */
    boolean acceptsSpecies(TargetSpecies target, String species) {
        if (species == null) return target == TargetSpecies.BOTH;
        return switch (species) {
            case "DOG" -> target == TargetSpecies.DOG || target == TargetSpecies.BOTH;
            case "CAT" -> target == TargetSpecies.CAT || target == TargetSpecies.BOTH;
            default -> false;
        };
    }

    /** When the pet's age is unknown the age bounds cannot be checked, so the product is kept. */
    boolean acceptsAge(ProductCandidate p, Integer ageMonths) {
        if (ageMonths == null) return true;
        if (p.minJoinAgeMonths() != null && ageMonths < p.minJoinAgeMonths()) return false;
        return p.maxJoinAgeMonths() == null || ageMonths <= p.maxJoinAgeMonths();
    }

    ScoredProduct score(ProductCandidate p, List<CoverageNeed> needs, RuleSet rules, LocalDate today, int staleDays) {
        int totalPoints = 0, matchedPoints = 0;
        List<String> matched = new ArrayList<>();
        for (CoverageNeed need : needs) {
            int points = rules.integer("SCORE.POINTS." + need.importance().name());
            totalPoints += points;
            if (p.coverageCodes().contains(need.code())) {
                matchedPoints += points;
                matched.add(need.code());
            }
        }
        double fit = totalPoints == 0 ? 0 : (double) matchedPoints / totalPoints;
        double rate = p.coverageRatePercent() == null ? 0 : clamp(p.coverageRatePercent() / 100.0);
        double deductible = p.deductibleAmount() == null ? 0
                : 1 - clamp(p.deductibleAmount().doubleValue() / rules.integer("SCORE.DEDUCTIBLE_CAP"));
        double waiting = p.waitingPeriodDays() == null ? 0
                : 1 - clamp((double) p.waitingPeriodDays() / rules.integer("SCORE.WAITING_CAP_DAYS"));

        int wCoverage = rules.integer("SCORE.W_COVERAGE"), wRate = rules.integer("SCORE.W_RATE");
        int wDeductible = rules.integer("SCORE.W_DEDUCTIBLE"), wWaiting = rules.integer("SCORE.W_WAITING");
        int weightSum = wCoverage + wRate + wDeductible + wWaiting;
        double raw = weightSum == 0 ? 0
                : 100.0 * (wCoverage * fit + wRate * rate + wDeductible * deductible + wWaiting * waiting) / weightSum;
        int score = BigDecimal.valueOf(raw).setScale(0, java.math.RoundingMode.HALF_UP).intValue();

        boolean stale = ChronoUnit.DAYS.between(p.sourceCheckedAt(), today) > staleDays;
        return new ScoredProduct(p, score, List.copyOf(matched), stale);
    }

    private double clamp(double v) { return Math.max(0, Math.min(1, v)); }

}
