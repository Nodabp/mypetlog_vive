package com.mypetlog.mypetlogapi.insurance.engine;

import com.mypetlog.entity.insurance.CoverageImportance;
import com.mypetlog.entity.insurance.TargetSpecies;
import com.mypetlog.mypetlogapi.insurance.engine.EngineModels.*;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class HealthHistoryEngineTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 28);
    private static final PetProfile ADULT_DOG = new PetProfile("DOG", 36);
    private final RecommendationEngine engine = new RecommendationEngine();
    private final HealthHistoryMatcher matcher = new HealthHistoryMatcher();

    /** Same values as migration V6 (rule set v2 = v1 + HISTORY.*). */
    static RuleSet v2() {
        Map<String, String> v = new HashMap<>(valuesOfV1());
        v.put("HISTORY.LOOKBACK_MONTHS", "24");
        v.put("HISTORY.RECENT_MONTHS", "12");
        v.put("HISTORY.IMPORTANCE", "HIGH");
        v.put("HISTORY.CODES", "PATELLA,DENTAL,SKIN,HEART,URINARY,SPINE,EYE");
        v.put("HISTORY.KEYWORDS.PATELLA", "슬개골,탈구");
        v.put("HISTORY.KEYWORDS.DENTAL", "치주,치석,발치,치은염");
        v.put("HISTORY.KEYWORDS.SKIN", "피부염,아토피,농피증,알레르기");
        v.put("HISTORY.KEYWORDS.HEART", "심장,승모판,심비대");
        v.put("HISTORY.KEYWORDS.URINARY", "신장,요로,방광,결석");
        v.put("HISTORY.KEYWORDS.SPINE", "디스크,추간판");
        v.put("HISTORY.KEYWORDS.EYE", "백내장,각막,결막염");
        return RuleSet.of("v2", v);
    }

    private static Map<String, String> valuesOfV1() {
        // Re-use the v1 fixture of the engine test through a RuleSet round trip is not possible, so list the keys.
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
        return v;
    }

    private static final List<ProductCandidate> PRODUCTS = List.of(
            product(1, "PATELLA", "SURGERY"),
            product(2, "DENTAL", "SURGERY"),
            product(3, "ACCIDENT"));

    private static ProductCandidate product(long id, String... codes) {
        return RecommendationEngineTest.product(id, TargetSpecies.DOG, null, null, 70, 20000, 14, TODAY, codes);
    }

    private List<HistoryTag> derive(HealthRecordInput... records) {
        return matcher.derive(List.of(records), v2(), TODAY);
    }

    @Test
    void keywordsMapToCoverageCodesWithTheLatestVisit() {
        List<HistoryTag> tags = derive(
                new HealthRecordInput(LocalDate.of(2026, 3, 1), "슬개골 탈구 2기 경과 관찰"),
                new HealthRecordInput(LocalDate.of(2026, 9, 10), "추적 검사 탈구 없음"),
                new HealthRecordInput(LocalDate.of(2025, 12, 1), "치석 제거 스케일링"));
        assertEquals(List.of(new HistoryTag("DENTAL", LocalDate.of(2025, 12, 1)),
                new HistoryTag("PATELLA", LocalDate.of(2026, 9, 10))), tags);
    }

    @Test
    void recordsOutsideTheLookbackWindowOrWithoutKeywordsAreIgnored() {
        assertEquals(List.of(), derive(
                new HealthRecordInput(LocalDate.of(2024, 11, 27), "슬개골 탈구"),       // one day outside 24 months
                new HealthRecordInput(LocalDate.of(2026, 5, 1), "예방접종"),
                new HealthRecordInput(LocalDate.of(2026, 5, 1), null)));
        assertEquals(1, derive(new HealthRecordInput(LocalDate.of(2024, 11, 28), "슬개골")).size());   // boundary day counts
    }

    @Test
    void sameBreedAndAgeWithDifferentRecordsGiveDifferentNeedsAndScores() {
        List<BreedRisk> risks = List.of(new BreedRisk("SKIN", "피부", CoverageImportance.MEDIUM));
        List<HistoryTag> patella = derive(new HealthRecordInput(LocalDate.of(2026, 8, 1), "슬개골 탈구"));
        List<HistoryTag> dental = derive(new HealthRecordInput(LocalDate.of(2026, 8, 1), "치주 질환 발치"));

        EngineResult a = engine.recommend(ADULT_DOG, risks, PRODUCTS, v2(), TODAY, patella);
        EngineResult b = engine.recommend(ADULT_DOG, risks, PRODUCTS, v2(), TODAY, dental);
        EngineResult none = engine.recommend(ADULT_DOG, risks, PRODUCTS, v2(), TODAY);

        assertEquals("PATELLA", a.needs().get(0).code());
        assertEquals("DENTAL", b.needs().get(0).code());
        assertNotEquals(a.needs(), b.needs());
        assertEquals(1L, a.products().get(0).product().productId());
        assertEquals(2L, b.products().get(0).product().productId());
        assertNotEquals(scores(a), scores(b));
        assertNotEquals(scores(a), scores(none));
    }

    @Test
    void noHistoryOrEmptyTagsBehaveExactlyLikeBefore() {
        List<BreedRisk> risks = List.of(new BreedRisk("PATELLA", "슬개골", CoverageImportance.HIGH));
        EngineResult before = engine.recommend(ADULT_DOG, risks, PRODUCTS, RecommendationEngineTest.v1(), TODAY);
        EngineResult withEmpty = engine.recommend(ADULT_DOG, risks, PRODUCTS, RecommendationEngineTest.v1(), TODAY, List.of());

        assertEquals(before, withEmpty);
        assertEquals(List.of(), withEmpty.historyTags());
        assertFalse(withEmpty.historyCaution());
        assertTrue(withEmpty.needs().stream().noneMatch(n -> n.source() == NeedSource.HEALTH_HISTORY));
        // v2 values with no tags give the same needs and scores as v1.
        EngineResult v2NoTags = engine.recommend(ADULT_DOG, risks, PRODUCTS, v2(), TODAY, List.of());
        assertEquals(before.needs(), v2NoTags.needs());
        assertEquals(scores(before), scores(v2NoTags));
    }

    @Test
    void historyMergesWithBreedNeedWithoutDuplicateAndKeepsTheStrongerImportance() {
        List<BreedRisk> risks = List.of(new BreedRisk("SKIN", "피부", CoverageImportance.MEDIUM));
        List<HistoryTag> skin = derive(new HealthRecordInput(LocalDate.of(2026, 8, 1), "아토피 피부염"));

        EngineResult result = engine.recommend(ADULT_DOG, risks, PRODUCTS, v2(), TODAY, skin);

        List<CoverageNeed> skinNeeds = result.needs().stream().filter(n -> n.code().equals("SKIN")).toList();
        assertEquals(1, skinNeeds.size());
        CoverageNeed need = skinNeeds.get(0);
        assertEquals(NeedSource.HEALTH_HISTORY, need.source());
        assertEquals(CoverageImportance.HIGH, need.importance());
        assertEquals("품종 위험 태그: 피부 · 최근 24개월 진료 기록 반영", need.reason());
        // Never lowers an existing importance.
        EngineResult high = engine.recommend(ADULT_DOG, List.of(new BreedRisk("SKIN", "피부", CoverageImportance.HIGH)),
                PRODUCTS, v2(), TODAY, skin);
        assertEquals(CoverageImportance.HIGH, high.needs().stream().filter(n -> n.code().equals("SKIN")).findFirst().orElseThrow().importance());
    }

    @Test
    void cautionOnlyForRecentVisits() {
        EngineResult recent = engine.recommend(ADULT_DOG, List.of(), PRODUCTS, v2(), TODAY,
                derive(new HealthRecordInput(LocalDate.of(2026, 11, 28).minusMonths(12), "슬개골")));
        EngineResult old = engine.recommend(ADULT_DOG, List.of(), PRODUCTS, v2(), TODAY,
                derive(new HealthRecordInput(LocalDate.of(2026, 11, 28).minusMonths(13), "슬개골")));
        assertTrue(recent.historyCaution());
        assertFalse(old.historyCaution());
        assertEquals(1, old.historyTags().size());
    }

    @Test
    void historyTagsContainNoRecordText() {
        String secret = "슬개골 탈구 비밀진단문구";
        List<HistoryTag> tags = derive(new HealthRecordInput(LocalDate.of(2026, 8, 1), secret));
        EngineResult result = engine.recommend(ADULT_DOG, List.of(), PRODUCTS, v2(), TODAY, tags);
        assertFalse(result.toString().contains("비밀진단문구"));
    }

    private static Map<Long, Integer> scores(EngineResult r) {
        return r.products().stream().collect(java.util.stream.Collectors.toMap(s -> s.product().productId(), ScoredProduct::score));
    }
}
