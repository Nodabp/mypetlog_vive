package com.mypetlog.ai;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

class ExplanationValidatorTest {

    private final ExplanationValidator validator = new ExplanationValidator(new AiProperties.Validation(null, null, null));
    private final ExplanationRequest request = new ExplanationRequest(
            new ExplanationRequest.PetProfile(ExplanationRequest.Species.DOG, "말티즈", ExplanationRequest.AgeBand.ADULT),
            List.of(new ExplanationRequest.CoverageNeed("PATELLA", "슬개골 보장", "HIGH", "보장 비율 70% 이상을 봅니다.")),
            List.of(new ExplanationRequest.ProductCandidate("상품 A", 82, List.of("PATELLA"))));

    private String reason(String text) {
        return validator.violation(text, request).orElse("OK");
    }

    @Test
    void acceptsGroundedText() {
        assertThat(reason("슬개골 보장이 필요한 품종입니다. 보장 비율 70% 이상인 상품을 살펴볼 수 있습니다.")).isEqualTo("OK");
    }

    @Test
    void rejectsEmptyAndTooLong() {
        assertThat(reason("  ")).isEqualTo("EMPTY");
        assertThat(reason("가".repeat(601))).isEqualTo("TOO_LONG");
    }

    @Test
    void rejectsTooManySentences() {
        assertThat(reason("가나다. 라마바. 사아자. 차카타. 파하가. 나다라. 마바사.")).isEqualTo("TOO_MANY_SENTENCES");
    }

    @Test
    void rejectsForbiddenPhrasesIgnoringSpaces() {
        assertThat(reason("지금 신청 하시면 좋습니다.")).isEqualTo("FORBIDDEN_PHRASE");
        assertThat(reason("이 상품은 최고의 상품 입니다.")).isEqualTo("FORBIDDEN_PHRASE");
        assertThat(reason("지금 가입하세요.")).isEqualTo("FORBIDDEN_PHRASE");
    }

    @Test
    void forbiddenListIsConfigurable() {
        ExplanationValidator custom = new ExplanationValidator(new AiProperties.Validation(null, null, List.of("특별표현")));
        assertThat(custom.violation("지금 가입하세요.", request)).isEmpty();
        assertThat(custom.violation("특별 표현입니다.", request)).contains("FORBIDDEN_PHRASE");
    }

    @Test
    void rejectsMoneyAndPercentNotInEvidence() {
        assertThat(reason("월 3만원 정도입니다.")).isEqualTo("UNGROUNDED_NUMBER");
        assertThat(reason("보장 비율 90%입니다.")).isEqualTo("UNGROUNDED_NUMBER");
        assertThat(reason("자기부담금 10,000원이 있습니다.")).isEqualTo("UNGROUNDED_NUMBER");
    }

    @Test
    void allowsNumbersWithoutMoneyUnit() {
        assertThat(reason("후보 상품은 1개입니다.")).isEqualTo("OK");
    }
}
