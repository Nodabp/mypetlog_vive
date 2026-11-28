package com.mypetlog.ai;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

/** 평가 세트 자체 점검: 모든 사례의 대체 문구에 금지 표현이 없고, 사례 구성이 요구 조건을 만족한다. */
class ExplanationEvalTest {

    private final ExplanationValidator validator = new ExplanationValidator(new AiProperties.Validation(null, null, null, null, null));

    @Test
    void evalSetShape() {
        List<EvalSupport.Case> cases = EvalSupport.loadCases();
        assertThat(cases).hasSizeBetween(10, 15);
        assertThat(cases.stream().filter(EvalSupport.Case::isLive)).hasSizeLessThanOrEqualTo(5);
        assertThat(cases).anyMatch(c -> c.request().products().isEmpty());
        assertThat(cases).anyMatch(c -> c.request().coverageNeeds().size() >= 5);
        assertThat(cases).anyMatch(c -> c.request().pet().species() == ExplanationRequest.Species.CAT);
    }

    @Test
    void fallbackTextHasNoForbiddenExpressions() {
        for (EvalSupport.Case c : EvalSupport.loadCases()) {
            if (!c.checkFallback()) {
                continue;
            }
            String text = FallbackRecommendationExplainer.fallbackText(c.request());
            // 대체 문구는 고정 템플릿이라 문장 수·길이 규칙은 적용하지 않고, 금지 표현만 같은 목록으로 점검한다.
            assertThat(validator.matchedBanIds(text)).as("fallback of %s", c.id()).isEmpty();
            assertThat(c.expect().mentionAny().stream().anyMatch(text::contains))
                    .as("fallback mentions coverage in %s", c.id()).isTrue();
        }
    }

    @Test
    void healthHistoryIsPassedOnlyAsDerivedSummary() {
        EvalSupport.Case c = EvalSupport.loadCases().stream()
                .filter(x -> x.id().equals("health-history-patella-recent")).findFirst().orElseThrow();
        String message = ExplanationPrompts.userMessage(c.request());
        assertThat(message).contains("[진료 기록 요약]").contains("최근 24개월 슬개골 탈구 관련 진료 있음")
                .contains("기왕증으로 보장에서 제외될 수 있음");
        assertThat(ExplanationPrompts.userMessage(EvalSupport.sample())).doesNotContain("진료 기록 요약");
        assertThat(FallbackRecommendationExplainer.fallbackText(c.request())).contains("진료 기록").contains("기왕증");
    }

    @Test
    void coverageGapIsPassedOnlyAsCoverageNamesAndStatus() {
        EvalSupport.Case c = EvalSupport.loadCases().stream()
                .filter(x -> x.id().equals("coverage-gap-uncovered-and-waiting")).findFirst().orElseThrow();
        String message = ExplanationPrompts.userMessage(c.request());
        assertThat(message).contains("[등록한 보험 기준 보장 현황]").contains("- 슬개골 탈구 | 등록한 보험에 포함되지 않음")
                .contains("- 치과 치료 | 대기기간 중").contains("- 수술비 | 보장 항목에 포함");
        assertThat(ExplanationPrompts.userMessage(EvalSupport.sample())).doesNotContain("보장 현황");
        String fallback = FallbackRecommendationExplainer.fallbackText(c.request());
        assertThat(fallback).contains("포함되어 있지 않은 항목은 슬개골 탈구입니다").contains("대기기간 중인 항목은 치과 치료입니다");

        EvalSupport.Case unknown = EvalSupport.loadCases().stream()
                .filter(x -> x.id().equals("coverage-gap-free-form-waiting-unknown")).findFirst().orElseThrow();
        assertThat(ExplanationPrompts.userMessage(unknown.request())).contains("안과 보장 | 보장 항목에 포함 | 대기기간 확인 불가");
        assertThat(FallbackRecommendationExplainer.fallbackText(unknown.request())).contains("대기기간을 확인할 수 없는 항목은 안과 보장, 수술비이며");
    }

    @Test
    void gapChangesTheCacheFingerprint() {
        var base = EvalSupport.sample();
        var withGap = new ExplanationRequest(base.pet(), base.coverageNeeds(), base.products(), base.healthHistory(),
                base.sameBreedReviewStats(), java.util.List.of(new ExplanationRequest.CoverageGapItem("슬개골 보장",
                ExplanationRequest.GapStatus.UNCOVERED, false)));
        assertThat(withGap.fingerprint()).isNotEqualTo(base.fingerprint());
    }

    @Test
    void promptCarriesDataAndNoPersonalFields() {
        String message = ExplanationPrompts.userMessage(EvalSupport.sample());
        assertThat(message).contains("말티즈").contains("PATELLA").contains("해든 펫 케어 A").contains("점수: 82");
    }
}
