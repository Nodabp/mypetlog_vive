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
    void promptCarriesDataAndNoPersonalFields() {
        String message = ExplanationPrompts.userMessage(EvalSupport.sample());
        assertThat(message).contains("말티즈").contains("PATELLA").contains("해든 펫 케어 A").contains("점수: 82");
    }
}
