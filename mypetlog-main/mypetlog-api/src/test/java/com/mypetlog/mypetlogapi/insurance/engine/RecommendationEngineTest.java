package com.mypetlog.mypetlogapi.insurance.engine;

import com.mypetlog.entity.insurance.CoverageImportance;
import com.mypetlog.entity.insurance.TargetSpecies;
import com.mypetlog.mypetlogapi.insurance.engine.EngineModels.*;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class RecommendationEngineTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 28);
    private final RecommendationEngine engine = new RecommendationEngine();

    /** Same values as migration V3 (rule set v1). */
    static RuleSet v1() {
        Map<String, String> v = new HashMap<>();
        v.put("NEED.BASE.CODES", "ACCIDENT,SURGERY,HOSPITALIZATION");
        v.put("NEED.BASE.IMPORTANCE", "MEDIUM");
        v.put("NEED.PUPPY.MAX_MONTHS", "12");
        v.put("NEED.PUPPY.CODES", "ACCIDENT");
        v.put("NEED.PUPPY.IMPORTANCE", "HIGH");
        v.put("NEED.SENIOR.MIN_YEARS.DOG", "7");
        v.put("NEED.SENIOR.MIN_YEARS.CAT", "10");
        v.put("NEED.SENIOR.CODES", "HEART,JOINT,DENTAL,URINARY,EYE");
        v.put("NEED.SENIOR.IMPORTANCE", "MEDIUM");
        v.put("SCORE.W_COVERAGE", "60");
        v.put("SCORE.W_RATE", "20");
        v.put("SCORE.W_DEDUCTIBLE", "10");
        v.put("SCORE.W_WAITING", "10");
        v.put("SCORE.POINTS.HIGH", "3");
        v.put("SCORE.POINTS.MEDIUM", "2");
        v.put("SCORE.POINTS.LOW", "1");
        v.put("SCORE.DEDUCTIBLE_CAP", "100000");
        v.put("SCORE.WAITING_CAP_DAYS", "90");
        v.put("SOURCE.STALE_DAYS", "180");
        v.put("RESULT.MAX_PRODUCTS", "5");
        return RuleSet.of("v1", v);
    }

    static ProductCandidate product(long id, TargetSpecies species, Integer minAge, Integer maxAge, int rate,
                                    int deductible, int waiting, LocalDate checked, String... codes) {
        return new ProductCandidate(id, "상품" + id, "가상보험사", species, minAge, maxAge, new BigDecimal("30000.0000"), "KRW",
                rate, BigDecimal.valueOf(deductible), waiting, "https://example.invalid/" + id, checked, Set.of(codes));
    }

    private static final PetProfile ADULT_DOG = new PetProfile("DOG", 36);
    private static final List<BreedRisk> PATELLA = List.of(new BreedRisk("PATELLA", "슬개골", CoverageImportance.HIGH));

    @Test
    void sameInputGivesSameResultRegardlessOfInputOrder() {
        List<ProductCandidate> products = new ArrayList<>(List.of(
                product(1, TargetSpecies.DOG, null, null, 70, 20000, 14, TODAY, "PATELLA", "SURGERY"),
                product(2, TargetSpecies.BOTH, null, null, 80, 10000, 30, TODAY, "ACCIDENT", "SURGERY", "HOSPITALIZATION"),
                product(3, TargetSpecies.DOG, null, null, 70, 20000, 14, TODAY, "PATELLA", "SURGERY")));
        List<BreedRisk> risks = new ArrayList<>(List.of(
                new BreedRisk("SKIN", "피부", CoverageImportance.MEDIUM),
                new BreedRisk("PATELLA", "슬개골", CoverageImportance.HIGH)));

        EngineResult first = engine.recommend(ADULT_DOG, risks, products, v1(), TODAY);
        Collections.reverse(products);
        Collections.reverse(risks);
        EngineResult second = engine.recommend(ADULT_DOG, risks, products, v1(), TODAY);

        assertEquals(first, second);
        assertEquals(first, engine.recommend(ADULT_DOG, risks, products, v1(), TODAY));
        // Products 1 and 3 tie on score and matches: the lower id comes first.
        List<Long> order = first.products().stream().map(s -> s.product().productId()).toList();
        assertTrue(order.indexOf(1L) < order.indexOf(3L));
    }

    @Test
    void breedTagAgeAndBaseRulesProduceOrderedNeedsWithReasons() {
        EngineResult senior = engine.recommend(new PetProfile("DOG", 8 * 12), PATELLA, List.of(), v1(), TODAY);
        assertEquals(AgeBand.SENIOR, senior.ageBand());
        List<String> codes = senior.needs().stream().map(CoverageNeed::code).toList();
        // HIGH first (PATELLA), then MEDIUM alphabetically.
        assertEquals(List.of("PATELLA", "ACCIDENT", "DENTAL", "EYE", "HEART", "HOSPITALIZATION", "JOINT", "SURGERY", "URINARY"), codes);
        assertEquals("품종 위험 태그: 슬개골", senior.needs().get(0).reason());
        assertEquals("노령(만 7세 이상)", senior.needs().stream().filter(n -> n.code().equals("HEART")).findFirst().orElseThrow().reason());
        assertEquals("기본 보장 항목", senior.needs().stream().filter(n -> n.code().equals("SURGERY")).findFirst().orElseThrow().reason());
    }

    @Test
    void puppyRuleRaisesAccidentToHighAndCatSeniorAgeIsLater() {
        EngineResult puppy = engine.recommend(new PetProfile("DOG", 6), List.of(), List.of(), v1(), TODAY);
        assertEquals(AgeBand.PUPPY, puppy.ageBand());
        CoverageNeed accident = puppy.needs().get(0);
        assertEquals("ACCIDENT", accident.code());
        assertEquals(CoverageImportance.HIGH, accident.importance());

        assertEquals(AgeBand.SENIOR, engine.recommend(new PetProfile("DOG", 84), List.of(), List.of(), v1(), TODAY).ageBand());
        assertEquals(AgeBand.ADULT, engine.recommend(new PetProfile("CAT", 84), List.of(), List.of(), v1(), TODAY).ageBand());
        assertEquals(AgeBand.SENIOR, engine.recommend(new PetProfile("CAT", 120), List.of(), List.of(), v1(), TODAY).ageBand());
        assertEquals(AgeBand.UNKNOWN, engine.recommend(new PetProfile("DOG", null), List.of(), List.of(), v1(), TODAY).ageBand());
    }

    @Test
    void speciesFilterKeepsOnlyAcceptingProducts() {
        List<ProductCandidate> products = List.of(
                product(1, TargetSpecies.DOG, null, null, 70, 0, 0, TODAY, "SURGERY"),
                product(2, TargetSpecies.CAT, null, null, 70, 0, 0, TODAY, "SURGERY"),
                product(3, TargetSpecies.BOTH, null, null, 70, 0, 0, TODAY, "SURGERY"));
        assertEquals(Set.of(1L, 3L), ids(engine.recommend(ADULT_DOG, List.of(), products, v1(), TODAY)));
        assertEquals(Set.of(2L, 3L), ids(engine.recommend(new PetProfile("CAT", 36), List.of(), products, v1(), TODAY)));
        assertEquals(Set.of(3L), ids(engine.recommend(new PetProfile(null, 36), List.of(), products, v1(), TODAY)));
        assertEquals(Set.of(), ids(engine.recommend(new PetProfile("BIRD", 36), List.of(), products, v1(), TODAY)));
    }

    @Test
    void joinAgeBoundsAreInclusiveAndUnknownAgeKeepsProducts() {
        List<ProductCandidate> products = List.of(
                product(1, TargetSpecies.BOTH, 3, 84, 70, 0, 0, TODAY, "SURGERY"),
                product(2, TargetSpecies.BOTH, null, null, 70, 0, 0, TODAY, "SURGERY"));
        assertEquals(Set.of(1L, 2L), ids(engine.recommend(new PetProfile("DOG", 84), List.of(), products, v1(), TODAY)));
        assertEquals(Set.of(2L), ids(engine.recommend(new PetProfile("DOG", 85), List.of(), products, v1(), TODAY)));
        assertEquals(Set.of(2L), ids(engine.recommend(new PetProfile("DOG", 2), List.of(), products, v1(), TODAY)));
        assertEquals(Set.of(1L, 2L), ids(engine.recommend(new PetProfile("DOG", 3), List.of(), products, v1(), TODAY)));
        assertEquals(Set.of(1L, 2L), ids(engine.recommend(new PetProfile("DOG", null), List.of(), products, v1(), TODAY)));
    }

    @Test
    void staleSourceIsFlaggedOnlyAfterTheConfiguredDays() {
        List<ProductCandidate> products = List.of(
                product(1, TargetSpecies.BOTH, null, null, 70, 0, 0, TODAY.minusDays(180), "SURGERY"),
                product(2, TargetSpecies.BOTH, null, null, 70, 0, 0, TODAY.minusDays(181), "SURGERY"),
                product(3, TargetSpecies.BOTH, null, null, 70, 0, 0, TODAY.plusDays(3), "SURGERY"));
        Map<Long, Boolean> stale = new HashMap<>();
        engine.recommend(ADULT_DOG, List.of(), products, v1(), TODAY).products()
                .forEach(s -> stale.put(s.product().productId(), s.staleSource()));
        assertEquals(Map.of(1L, false, 2L, true, 3L, false), stale);
    }

    @Test
    void perfectProductScores100AndMissingDataScoresLower() {
        EngineResult perfect = engine.recommend(ADULT_DOG, List.of(), List.of(
                product(1, TargetSpecies.DOG, null, null, 100, 0, 0, TODAY, "ACCIDENT", "SURGERY", "HOSPITALIZATION")), v1(), TODAY);
        assertEquals(100, perfect.products().get(0).score());
        assertEquals(List.of("ACCIDENT", "HOSPITALIZATION", "SURGERY"), perfect.products().get(0).matchedCoverageCodes().stream().sorted().toList());

        ProductCandidate sparse = new ProductCandidate(2L, "정보부족", "가상보험사", TargetSpecies.DOG, null, null, null, null,
                null, null, null, "https://example.invalid/2", TODAY, Set.of("SURGERY"));
        // One of three equally weighted needs covered: 60 * (2/6) = 20.
        assertEquals(20, engine.recommend(ADULT_DOG, List.of(), List.of(sparse), v1(), TODAY).products().get(0).score());
    }

    @Test
    void keepsOnlyTheConfiguredNumberOfBestProducts() {
        List<ProductCandidate> products = new ArrayList<>();
        for (long id = 1; id <= 8; id++) products.add(product(id, TargetSpecies.BOTH, null, null, (int) (10 * id), 0, 0, TODAY, "SURGERY"));
        EngineResult result = engine.recommend(ADULT_DOG, List.of(), products, v1(), TODAY);
        assertEquals(List.of(8L, 7L, 6L, 5L, 4L), result.products().stream().map(s -> s.product().productId()).toList());
    }

    @Test
    void missingRuleValueFailsLoudly() {
        RuleSet incomplete = RuleSet.of("broken", Map.of("NEED.BASE.CODES", "ACCIDENT"));
        assertThrows(IllegalStateException.class, () -> engine.recommend(ADULT_DOG, List.of(), List.of(), incomplete, TODAY));
    }

    /** Risks shaped like the V4 reference data: source tag as Korean label, coverage item is the mapped code. */
    @Test
    void v4BreedRisksMapToTheConfirmedCoverageItems() {
        List<BreedRisk> dachshund = List.of(
                new BreedRisk("SPINE", "척추·디스크", CoverageImportance.HIGH),
                new BreedRisk("DENTAL", "치과", CoverageImportance.MEDIUM));
        EngineResult dog = engine.recommend(ADULT_DOG, dachshund, List.of(), v1(), TODAY);
        assertEquals("SPINE", dog.needs().get(0).code());
        assertEquals(CoverageImportance.HIGH, dog.needs().get(0).importance());
        assertEquals("품종 위험 태그: 척추·디스크", dog.needs().get(0).reason());

        List<BreedRisk> frenchBulldog = List.of(
                new BreedRisk("RESPIRATORY", "단두종 호흡기", CoverageImportance.HIGH),
                new BreedRisk("SKIN", "피부", CoverageImportance.HIGH),
                new BreedRisk("SPINE", "척추·디스크", CoverageImportance.HIGH),
                new BreedRisk("EYE", "안과", CoverageImportance.HIGH));
        List<String> codes = engine.recommend(ADULT_DOG, frenchBulldog, List.of(), v1(), TODAY).needs().stream().map(CoverageNeed::code).toList();
        assertEquals(List.of("EYE", "RESPIRATORY", "SKIN", "SPINE"), codes.subList(0, 4));
    }

    /** Persian: KIDNEY (HIGH) and URINARY (MEDIUM) tags both map to the URINARY item; the stronger one must win. */
    @Test
    void kidneyAndUrinaryTagsOnTheSameItemKeepTheStrongerImportance() {
        List<BreedRisk> persian = List.of(
                new BreedRisk("URINARY", "비뇨기", CoverageImportance.MEDIUM),
                new BreedRisk("URINARY", "신장", CoverageImportance.HIGH),
                new BreedRisk("RESPIRATORY", "단두종 호흡기", CoverageImportance.HIGH));
        EngineResult cat = engine.recommend(new PetProfile("CAT", 36), persian, List.of(), v1(), TODAY);
        CoverageNeed urinary = cat.needs().stream().filter(n -> n.code().equals("URINARY")).findFirst().orElseThrow();
        assertEquals(CoverageImportance.HIGH, urinary.importance());
        assertEquals("품종 위험 태그: 신장", urinary.reason());
        assertEquals(1, cat.needs().stream().filter(n -> n.code().equals("URINARY")).count());
        assertEquals(List.of("RESPIRATORY", "URINARY"), cat.needs().subList(0, 2).stream().map(CoverageNeed::code).toList());
    }

    private static Set<Long> ids(EngineResult result) {
        return new TreeSet<>(result.products().stream().map(s -> s.product().productId()).toList());
    }
}
