package com.mypetlog.ai;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

import tools.jackson.databind.json.JsonMapper;

/** 설명 평가 세트(eval/explain-cases.json) 로더와 규칙 검사. */
final class EvalSupport {

    record Expect(int minSentences, int maxSentences, List<String> mentionAny) {
    }

    record Case(String id, Boolean live, Boolean fallbackCheck, ExplanationRequest request, Expect expect) {
        boolean isLive() {
            return live != null && live;
        }

        boolean checkFallback() {
            return fallbackCheck == null || fallbackCheck;
        }
    }

    /** sample() 사례(첫 번째)의 모든 규칙을 통과하는 설명. */
    static final String GOOD_TEXT = "말티즈 성견 기준으로 슬개골 보장과 치과 보장을 우선 살펴볼 필요가 있습니다. 해든 펫 케어 A는 점수 82로 두 보장을 모두 충족하고, 마루 반려 플랜은 점수 74로 슬개골 보장을 충족합니다. 실제 보장 내용과 면책 조건은 보험사 공식 약관에서 확인해 주세요.";

    private EvalSupport() {
    }

    static List<Case> loadCases() {
        try (InputStream in = EvalSupport.class.getResourceAsStream("/eval/explain-cases.json")) {
            return JsonMapper.builder().build().readValue(in,
                    JsonMapper.builder().build().getTypeFactory().constructCollectionType(List.class, Case.class));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    static ExplanationRequest sample() {
        return loadCases().getFirst().request();
    }

    /** 규칙 위반 목록(통과면 비어 있음). 금지 표현·숫자 창작·길이는 운영 검증기와 같은 기준을 쓴다. */
    static List<String> check(Case c, String text, ExplanationValidator validator) {
        List<String> failures = new ArrayList<>();
        validator.violation(text, c.request()).ifPresent(v -> failures.add(v));
        int sentences = ExplanationValidator.countSentences(text);
        if (sentences < c.expect().minSentences() || sentences > c.expect().maxSentences()) {
            failures.add("SENTENCE_COUNT=" + sentences);
        }
        if (c.expect().mentionAny().stream().noneMatch(text::contains)) {
            failures.add("NO_GROUNDED_MENTION");
        }
        return failures;
    }
}
