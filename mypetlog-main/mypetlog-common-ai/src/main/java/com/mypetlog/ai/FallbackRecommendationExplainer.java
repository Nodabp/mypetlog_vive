package com.mypetlog.ai;

import java.util.stream.Collectors;

import com.mypetlog.ai.ExplanationRequest.CoverageNeed;

/** LLM 없이 규칙 근거만으로 고정 문구를 만든다. */
public class FallbackRecommendationExplainer implements RecommendationExplainer {

    @Override
    public ExplanationResult explain(ExplanationRequest request) {
        return new ExplanationResult(fallbackText(request), ExplanationResult.Source.FALLBACK);
    }

    static String fallbackText(ExplanationRequest request) {
        var pet = request.pet();
        String breed = pet.breedName() == null || pet.breedName().isBlank() ? "" : pet.breedName() + " ";
        StringBuilder sb = new StringBuilder();
        sb.append(breed).append(pet.species().label()).append("(").append(pet.ageBand().label()).append(") 정보에 등록된 기준을 적용했습니다.");
        if (request.coverageNeeds().isEmpty()) {
            sb.append(" 현재 기준으로 별도로 강조할 보장 항목은 없습니다.");
        } else {
            sb.append(" 필요한 보장 항목은 ")
                    .append(request.coverageNeeds().stream().map(CoverageNeed::name).collect(Collectors.joining(", ")))
                    .append("입니다.");
            request.coverageNeeds().stream()
                    .filter(n -> n.reason() != null && !n.reason().isBlank())
                    .limit(2)
                    .forEach(n -> sb.append(' ').append(n.name()).append(": ").append(n.reason().strip()));
        }
        if (!request.healthHistory().isEmpty()) {
            sb.append(" 등록된 진료 기록에서 ")
                    .append(request.healthHistory().stream().map(h -> h.coverageName()).distinct().collect(Collectors.joining(", ")))
                    .append(" 관련 진료가 확인되어 해당 보장 항목을 반영했습니다.");
            if (request.healthHistory().stream().anyMatch(h -> h.recent())) {
                sb.append(" 기왕증으로 보장에서 제외될 수 있으니 약관을 확인해 주세요.");
            }
        }
        if (!request.products().isEmpty()) {
            sb.append(" 후보 상품은 ")
                    .append(request.products().stream().map(ExplanationRequest.ProductCandidate::name)
                            .collect(Collectors.joining(", ")))
                    .append("입니다.");
        }
        sb.append(" 정보 제공 목적이며 가입 권유가 아닙니다.");
        return sb.toString();
    }
}
