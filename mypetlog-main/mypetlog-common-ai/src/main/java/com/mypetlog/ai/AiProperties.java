package com.mypetlog.ai;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param enabled        false(기본)면 LLM을 호출하지 않고 고정 문구만 반환한다.
 * @param timeout        LLM 호출 제한 시간(타임리미터). 초과하면 고정 문구로 대체한다.
 * @param explainPrompt  설명 생성용 시스템 프롬프트 리소스 위치
 * @param models         작업별 모델 이름
 * @param circuitBreaker 서킷 브레이커 설정
 * @param validation     출력 검증 설정
 */
@ConfigurationProperties("com.mypetlog.ai")
public record AiProperties(boolean enabled, Duration timeout, String explainPrompt, Models models,
                           CircuitBreaker circuitBreaker, Validation validation) {

    static final String DEFAULT_MODEL = "deepseek-ai/DeepSeek-V4.1-Flash";
    static final String DEFAULT_EXPLAIN_PROMPT = "classpath:prompts/explain-system.txt";

    public AiProperties {
        timeout = timeout == null ? Duration.ofSeconds(10) : timeout;
        explainPrompt = (explainPrompt == null || explainPrompt.isBlank()) ? DEFAULT_EXPLAIN_PROMPT : explainPrompt;
        models = models == null ? new Models(null, null) : models;
        circuitBreaker = circuitBreaker == null ? new CircuitBreaker(null, null, null, null) : circuitBreaker;
        validation = validation == null ? new Validation(null, null, null, null, null) : validation;
    }

    /** @param explain 설명 생성 모델. @param extract 약관 추출 모델(3단계에서 사용, 지금은 키만 정의). */
    public record Models(String explain, String extract) {
        public Models {
            explain = blank(explain) ? DEFAULT_MODEL : explain;
            extract = blank(extract) ? DEFAULT_MODEL : extract;
        }
    }

    /**
     * @param failureRateThreshold    실패율(%) 이상이면 열린다
     * @param minimumNumberOfCalls    실패율을 계산하기 시작하는 최소 호출 수
     * @param slidingWindowSize       최근 호출 수 기준 윈도우
     * @param waitDurationInOpenState 열린 뒤 반열림으로 넘어가기까지 시간
     */
    public record CircuitBreaker(Float failureRateThreshold, Integer minimumNumberOfCalls,
                                 Integer slidingWindowSize, Duration waitDurationInOpenState) {
        public CircuitBreaker {
            failureRateThreshold = failureRateThreshold == null ? 50f : failureRateThreshold;
            minimumNumberOfCalls = minimumNumberOfCalls == null ? 5 : minimumNumberOfCalls;
            slidingWindowSize = slidingWindowSize == null ? 10 : slidingWindowSize;
            waitDurationInOpenState = waitDurationInOpenState == null ? Duration.ofSeconds(30) : waitDurationInOpenState;
        }
    }

    /**
     * @param minLength            출력 최소 글자 수(guide §4.1 권장 100)
     * @param maxLength            출력 최대 글자 수(guide §4.1 권장 320)
     * @param minSentences         출력 최소 문장 수(2)
     * @param maxSentences         출력 최대 문장 수(4)
     * @param forbiddenExpressions 금지 표현 정규식 리소스(ID<TAB>정규식, BAN-01~36). 코드에 하드코딩하지 않는다.
     */
    public record Validation(Integer minLength, Integer maxLength, Integer minSentences, Integer maxSentences,
                             String forbiddenExpressions) {

        static final String DEFAULT_FORBIDDEN = "classpath:validation/forbidden-expressions.txt";

        public Validation {
            minLength = minLength == null ? 100 : minLength;
            maxLength = maxLength == null ? 320 : maxLength;
            minSentences = minSentences == null ? 2 : minSentences;
            maxSentences = maxSentences == null ? 4 : maxSentences;
            forbiddenExpressions = blank(forbiddenExpressions) ? DEFAULT_FORBIDDEN : forbiddenExpressions;
        }
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }
}
