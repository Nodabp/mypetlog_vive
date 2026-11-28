package com.mypetlog.ai;

/** 추천 설명 생성 포트. 서비스 코드는 Spring AI 타입이 아니라 이 인터페이스에만 의존한다. */
public interface RecommendationExplainer {

    /** 항상 결과를 반환한다. LLM 실패·타임아웃·비활성 시 {@link ExplanationResult.Source#FALLBACK}. */
    ExplanationResult explain(ExplanationRequest request);

    /** 설명을 만든 모델 이름. LLM을 쓰지 않는 구현은 null. 설명 캐시 키와 기록(modelVersion)에 쓴다. */
    default String modelVersion() {
        return null;
    }
}
