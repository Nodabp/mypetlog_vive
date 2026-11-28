package com.mypetlog.ai;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Callable;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.beans.factory.DisposableBean;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.timelimiter.TimeLimiter;
import io.github.resilience4j.timelimiter.TimeLimiterConfig;

/**
 * Spring AI {@link ChatClient} 기반 구현. 타임리미터와 서킷 브레이커(Resilience4j)로 감싸고,
 * 오류·타임아웃·서킷 열림·출력 검증 실패면 고정 문구로 대체한다. 로그에는 사유 코드와 예외 클래스 이름만 남긴다.
 */
public class ChatClientRecommendationExplainer implements RecommendationExplainer, DisposableBean {

    private static final Logger log = LoggerFactory.getLogger(ChatClientRecommendationExplainer.class);

    private final ChatClient chatClient;
    private final AiProperties properties;
    private final String systemPrompt;
    private final ExplanationValidator validator;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private final TimeLimiter timeLimiter;
    private final CircuitBreaker circuitBreaker;

    public ChatClientRecommendationExplainer(ChatClient chatClient, AiProperties properties, String systemPrompt) {
        this.chatClient = chatClient;
        this.properties = properties;
        this.systemPrompt = systemPrompt;
        this.validator = new ExplanationValidator(properties.validation());
        this.timeLimiter = TimeLimiter.of("ai-explain", TimeLimiterConfig.custom()
                .timeoutDuration(properties.timeout())
                .cancelRunningFuture(true)
                .build());
        AiProperties.CircuitBreaker cb = properties.circuitBreaker();
        this.circuitBreaker = CircuitBreaker.of("ai-explain", CircuitBreakerConfig.custom()
                .failureRateThreshold(cb.failureRateThreshold())
                .minimumNumberOfCalls(cb.minimumNumberOfCalls())
                .slidingWindowSize(cb.slidingWindowSize())
                .waitDurationInOpenState(cb.waitDurationInOpenState())
                .build());
    }

    @Override
    public ExplanationResult explain(ExplanationRequest request) {
        String text;
        try {
            Callable<String> guarded = CircuitBreaker.decorateCallable(circuitBreaker,
                    TimeLimiter.decorateFutureSupplier(timeLimiter,
                            () -> CompletableFuture.supplyAsync(() -> callModel(request), executor)));
            text = guarded.call();
        } catch (CallNotPermittedException e) {
            log.warn("AI explanation skipped: reason=CIRCUIT_OPEN");
            return fallback(request);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return fallback(request);
        } catch (Exception e) {
            // 요청 헤더·키가 로그에 남지 않도록 예외 클래스 이름만 기록한다.
            Throwable cause = e.getCause() != null ? e.getCause() : e;
            log.warn("AI explanation failed: reason=CALL_FAILED type={}", cause.getClass().getSimpleName());
            return fallback(request);
        }
        Optional<String> violation = validator.violation(text, request);
        if (violation.isPresent()) {
            log.warn("AI explanation rejected: reason={}", violation.get());
            return fallback(request);
        }
        return new ExplanationResult(text.strip(), ExplanationResult.Source.LLM);
    }

    private String callModel(ExplanationRequest request) {
        return chatClient.prompt()
                .system(systemPrompt)
                .user(ExplanationPrompts.userMessage(request))
                .options(ChatOptions.builder().model(properties.models().explain()))
                .call()
                .content();
    }

    private ExplanationResult fallback(ExplanationRequest request) {
        return new FallbackRecommendationExplainer().explain(request);
    }

    @Override
    public String modelVersion() {
        return properties.models().explain();
    }

    CircuitBreaker circuitBreaker() {
        return circuitBreaker;
    }

    @Override
    public void destroy() {
        executor.shutdownNow();
    }
}
