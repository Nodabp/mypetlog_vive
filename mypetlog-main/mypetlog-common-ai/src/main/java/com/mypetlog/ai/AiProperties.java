package com.mypetlog.ai;

import java.time.Duration;
import java.util.List;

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
        validation = validation == null ? new Validation(null, null, null) : validation;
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
     * @param maxLength        출력 최대 글자 수
     * @param maxSentences     출력 최대 문장 수
     * @param forbiddenPhrases 금지 표현(공백 무시 비교). 지정하면 기본 목록을 대체한다.
     */
    public record Validation(Integer maxLength, Integer maxSentences, List<String> forbiddenPhrases) {

        static final List<String> DEFAULT_FORBIDDEN = List.of(
                "가입하세요", "가입해 보세요", "가입해보세요", "가입을 추천", "가입을 권", "가입하시길",
                "지금 신청", "지금 가입", "신청하세요", "서둘러", "놓치지 마",
                "최고의 상품", "최고의 보험", "가장 좋은 상품", "가장 좋은 보험", "가장 좋습니다", "압도적",
                "무조건", "반드시 가입", "100% 보장", "전액 보장", "확실히 보장", "보장을 약속");

        public Validation {
            maxLength = maxLength == null ? 600 : maxLength;
            maxSentences = maxSentences == null ? 6 : maxSentences;
            forbiddenPhrases = forbiddenPhrases == null ? DEFAULT_FORBIDDEN : List.copyOf(forbiddenPhrases);
        }
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }
}
