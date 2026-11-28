package com.mypetlog.ai;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;

/** 연속 실패 후 서킷이 열리면 LLM 서버를 호출하지 않고 즉시 대체 문구를 반환한다. */
@SpringBootTest(classes = AiTestApplication.class, properties = {
        "com.mypetlog.ai.enabled=true",
        "com.mypetlog.ai.timeout=4s",
        "com.mypetlog.ai.circuit-breaker.minimum-number-of-calls=3",
        "com.mypetlog.ai.circuit-breaker.sliding-window-size=3",
        "com.mypetlog.ai.circuit-breaker.wait-duration-in-open-state=60s",
        "spring.ai.openai.api-key=test-key-not-real",
        "spring.ai.openai.max-retries=0"
})
class ResilienceTest {

    static FakeOpenAiServer server;

    @BeforeAll
    static void start() throws IOException {
        server = new FakeOpenAiServer();
    }

    @AfterAll
    static void stop() {
        server.close();
    }

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) throws IOException {
        if (server == null) {
            server = new FakeOpenAiServer();
        }
        registry.add("spring.ai.openai.base-url", () -> server.baseUrl() + "/v1");
    }

    @Autowired
    RecommendationExplainer explainer;

    @Test
    void opensCircuitAfterRepeatedFailuresAndSkipsTheServer() {
        server.status = 500;
        ExplanationRequest request = EvalSupport.sample();

        for (int i = 0; i < 3; i++) {
            assertThat(explainer.explain(request).source()).isEqualTo(ExplanationResult.Source.FALLBACK);
        }
        int hitsWhenOpened = server.hits.get();
        server.status = 200;

        long start = System.nanoTime();
        ExplanationResult result = explainer.explain(request);
        long millis = (System.nanoTime() - start) / 1_000_000;

        CircuitBreaker breaker = ((ChatClientRecommendationExplainer) explainer).circuitBreaker();
        assertThat(breaker.getState()).isEqualTo(CircuitBreaker.State.OPEN);
        assertThat(result.source()).isEqualTo(ExplanationResult.Source.FALLBACK);
        assertThat(server.hits.get()).isEqualTo(hitsWhenOpened);
        assertThat(millis).isLessThan(500);
    }
}
