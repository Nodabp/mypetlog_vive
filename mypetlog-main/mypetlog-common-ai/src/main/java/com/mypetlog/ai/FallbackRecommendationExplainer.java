package com.mypetlog.ai;

import java.util.stream.Collectors;

/** LLM 없이 규칙 근거만으로 고정 문구를 만든다. */
public class FallbackRecommendationExplainer implements RecommendationExplainer {

    @Override
    public ExplanationResult explain(ExplanationRequest request) {
        return new ExplanationResult(fallbackText(request), ExplanationResult.Source.FALLBACK);
    }

    static String fallbackText(ExplanationRequest request) {
        String subject = request == null || request.subject() == null || request.subject().isBlank()
                ? "이 항목" : request.subject();
        String reasons = request == null ? "" : request.evidences().stream()
                .collect(Collectors.joining(" "));
        String base = subject + "은(는) 입력하신 정보와 등록된 기준에 따라 선정되었습니다.";
        return reasons.isBlank() ? base : base + " " + reasons;
    }
}
