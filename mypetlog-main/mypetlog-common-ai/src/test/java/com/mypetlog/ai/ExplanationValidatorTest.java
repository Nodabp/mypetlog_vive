package com.mypetlog.ai;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.TreeMap;

import org.junit.jupiter.api.Test;

class ExplanationValidatorTest {

    private final ExplanationValidator validator =
            new ExplanationValidator(new AiProperties.Validation(null, null, null, null, null));
    private final ExplanationRequest request = EvalSupport.sample();

    private String reason(String text) {
        return validator.violation(text, request).orElse("OK");
    }

    /** BAN-01~36 각각을 일으키는 대표 구절(copy guide §3.2 금지 표현 열). */
    private static final Map<String, String> BAN_SAMPLES = new TreeMap<>(Map.ofEntries(
            Map.entry("BAN-01", "가입하세요"), Map.entry("BAN-02", "지금 가입"), Map.entry("BAN-03", "가입하기"),
            Map.entry("BAN-04", "이 상품을 선택하세요"), Map.entry("BAN-05", "가입하지 않으면 손해"),
            Map.entry("BAN-06", "견적 받기"), Map.entry("BAN-07", "최고"), Map.entry("BAN-08", "가장 좋은"),
            Map.entry("BAN-09", "베스트"), Map.entry("BAN-10", "최적의 상품"), Map.entry("BAN-11", "타사 대비 우수"),
            Map.entry("BAN-12", "가성비 최고"), Map.entry("BAN-13", "강력 추천"), Map.entry("BAN-14", "무조건 보장"),
            Map.entry("BAN-15", "전액 보장"), Map.entry("BAN-16", "모든 질병 보장"), Map.entry("BAN-17", "확실히 보장"),
            Map.entry("BAN-18", "병원비 걱정 없는"), Map.entry("BAN-19", "조건 없이"), Map.entry("BAN-20", "가입 즉시 보장"),
            Map.entry("BAN-21", "서두르세요"), Map.entry("BAN-22", "병원비 폭탄"), Map.entry("BAN-23", "반드시 발병"),
            Map.entry("BAN-24", "필수 가입"), Map.entry("BAN-25", "후회하지 않으려면"), Map.entry("BAN-26", "가입 대행"),
            Map.entry("BAN-27", "맞춤 설계"), Map.entry("BAN-28", "마이펫로그에서 가입"), Map.entry("BAN-29", "제휴 할인"),
            Map.entry("BAN-30", "정확한 보험료"), Map.entry("BAN-31", "발병 확률"), Map.entry("BAN-32", "아마도"),
            Map.entry("BAN-33", "인기 상품"), Map.entry("BAN-34", "지급률이 높은"), Map.entry("BAN-35", "보험료가 오르지 않"),
            Map.entry("BAN-36", "모두 기본 보장")));

    @Test
    void acceptsGroundedText() {
        assertThat(reason(EvalSupport.GOOD_TEXT)).isEqualTo("OK");
    }

    @Test
    void loadsAll36ForbiddenExpressionsFromTheResource() {
        assertThat(BAN_SAMPLES).hasSize(36);
        for (var sample : BAN_SAMPLES.entrySet()) {
            assertThat(validator.matchedBanIds(sample.getValue()))
                    .as("%s <- %s", sample.getKey(), sample.getValue()).contains(sample.getKey());
        }
    }

    @Test
    void rejectsEveryForbiddenExpressionInAnOtherwiseValidText() {
        for (var sample : BAN_SAMPLES.entrySet()) {
            String text = EvalSupport.GOOD_TEXT + " " + sample.getValue() + "라고 쓰지 않습니다.";
            assertThat(reason(text)).as(sample.getKey()).startsWith("FORBIDDEN_PHRASE:BAN-");
        }
    }

    @Test
    void forbiddenCheckNormalizesSpacesMarkdownAndCase() {
        assertThat(validator.matchedBanIds("지금   가입")).contains("BAN-02");
        assertThat(validator.matchedBanIds("**최고**")).contains("BAN-07");
        assertThat(validator.matchedBanIds("best")).contains("BAN-09");
    }

    @Test
    void doesNotFlagNeutralInformation() {
        assertThat(validator.matchedBanIds("공시 기준 조건을 확인해 보실 수 있습니다. 가입 전 약관을 살펴봐 주세요.")).isEmpty();
    }

    @Test
    void rejectsEmptyShortAndTooLong() {
        assertThat(reason("  ")).isEqualTo("EMPTY");
        assertThat(reason("슬개골 보장을 살펴봅니다. 약관을 확인해 주세요.")).isEqualTo("TOO_SHORT");
        assertThat(reason(EvalSupport.GOOD_TEXT + " " + "가".repeat(200) + "입니다.")).isEqualTo("TOO_LONG");
    }

    @Test
    void enforcesTwoToFourSentences() {
        String one = "슬개골 보장과 치과 보장을 우선 살펴볼 필요가 있습니다 " + "가".repeat(100) + " 확인해 주세요.";
        assertThat(reason(one)).isEqualTo("TOO_FEW_SENTENCES");
        String five = ("슬개골 보장을 살펴봅니다. ").repeat(5) + "가".repeat(30) + "입니다.";
        assertThat(reason(five)).isEqualTo("TOO_MANY_SENTENCES");
    }

    @Test
    void requiresFormalHapsyoTone() {
        String casual = EvalSupport.GOOD_TEXT.replace("확인해 주세요.", "확인해요.");
        assertThat(reason(casual)).isEqualTo("TONE");
        assertThat(reason(EvalSupport.GOOD_TEXT.replace("확인해 주세요.", "확인한다."))).isEqualTo("TONE");
    }

    @Test
    void rejectsMarkdownEmojiUrlAndExclamation() {
        assertThat(reason("**" + EvalSupport.GOOD_TEXT + "**")).isEqualTo("FORMAT");
        assertThat(reason("- " + EvalSupport.GOOD_TEXT)).isEqualTo("FORMAT");
        assertThat(reason(EvalSupport.GOOD_TEXT + " 😀")).isEqualTo("FORMAT");
        assertThat(reason(EvalSupport.GOOD_TEXT + " https://example.com")).isEqualTo("FORMAT");
        assertThat(reason(EvalSupport.GOOD_TEXT.replace("있습니다.", "있습니다!"))).isEqualTo("FORMAT");
    }

    @Test
    void numberWhitelistRejectsAnyNumberNotInEvidence() {
        // 근거에 있는 82·74는 통과, 근거에 없는 숫자는 금액·비율이 아니어도 거부한다.
        assertThat(reason(EvalSupport.GOOD_TEXT.replace("점수 82로", "점수 90으로"))).isEqualTo("UNGROUNDED_NUMBER");
        assertThat(reason(EvalSupport.GOOD_TEXT.replace("두 보장을", "3가지 보장을"))).isEqualTo("UNGROUNDED_NUMBER");
        assertThat(reason(EvalSupport.GOOD_TEXT.replace("점수 82로", "월 3만원으로"))).isEqualTo("UNGROUNDED_NUMBER");
        assertThat(reason(EvalSupport.GOOD_TEXT.replace("점수 82로", "월 8만 2천원으로"))).isEqualTo("UNGROUNDED_NUMBER");
    }

    @Test
    void lengthAndSentenceLimitsAreConfigurable() {
        ExplanationValidator loose = new ExplanationValidator(new AiProperties.Validation(10, 1000, 1, 10, null));
        assertThat(loose.violation("슬개골 보장을 살펴봅니다.", request)).isEmpty();
    }

    @Test
    void sameBreedReviewStatsAreOptionalAndNumbersAreWhitelisted() {
        ExplanationRequest withStats = new ExplanationRequest(
                request.pet(),
                request.coverageNeeds(),
                request.products(),
                java.util.List.of(),
                java.util.List.of(new ExplanationRequest.ProductReviewStats("해든 펫 케어 A", 6L, 4.5, 4L, 1L, 1L)));

        String prompt = ExplanationPrompts.userMessage(withStats);
        assertThat(prompt).contains("[같은 품종 후기 집계]")
                .contains("해든 펫 케어 A")
                .contains("후기 수: 6")
                .contains("평균 별점: 4.5")
                .contains("지급: 4");
        assertThat(withStats.fingerprint()).isNotEqualTo(request.fingerprint());
        assertThat(ExplanationPrompts.userMessage(request)).doesNotContain("[같은 품종 후기 집계]");

        String grounded = "말티즈 성견 기준으로 슬개골 보장과 치과 보장을 우선 살펴볼 필요가 있습니다. "
                + "해든 펫 케어 A는 같은 품종 후기 6건 기준 평균 별점 4.5와 지급 4건이 집계되어 있습니다. "
                + "실제 보장 내용과 면책 조건은 보험사 공식 약관에서 확인해 주세요.";
        assertThat(validator.violation(grounded, withStats)).isEmpty();
    }

    @Test
    void forbiddenResourceIsConfigurable() {
        ExplanationValidator custom = new ExplanationValidator(new AiProperties.Validation(null, null, null, null,
                "classpath:validation/test-forbidden.txt"));
        assertThat(custom.matchedBanIds("지금 가입")).isEmpty();
        assertThat(custom.matchedBanIds("특별 표현")).containsExactly("TEST-01");
    }
}
