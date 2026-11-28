package com.mypetlog.ai;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** OpenAI 호환 가짜 서버로 정상·오류·타임아웃을 검증한다. base-url에는 /v1을 포함한다. */
@SpringBootTest(classes = AiTestApplication.class, properties = {
        "com.mypetlog.ai.enabled=true",
        "com.mypetlog.ai.timeout=4s",
        "spring.ai.openai.api-key=test-key-not-real",
        "com.mypetlog.ai.models.explain=test-model",
        "spring.ai.openai.max-retries=0"
})
class ChatClientExplainerTest {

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

    private final ExplanationRequest request = EvalSupport.sample();

    @BeforeEach
    void reset() {
        server.requests.clear();
        server.hits.set(0);
        server.status = 200;
        server.delayMillis = 0;
        server.responseText = EvalSupport.GOOD_TEXT;
    }

    @Test
    void returnsLlmTextOnSuccess() {
        ExplanationResult result = explainer.explain(request);

        assertThat(explainer).isInstanceOf(ChatClientRecommendationExplainer.class);
        assertThat(result.source()).isEqualTo(ExplanationResult.Source.LLM);
        assertThat(result.text()).startsWith("말티즈 성견 기준으로");
        FakeOpenAiServer.Recorded recorded = server.requests.getFirst();
        assertThat(recorded.method()).isEqualTo("POST");
        assertThat(recorded.path()).isEqualTo("/v1/chat/completions");
        assertThat(recorded.authorization()).isEqualTo("Bearer test-key-not-real");
        assertThat(recorded.body()).contains("test-model").contains("슬개골");
    }

    @Test
    void fallsBackOnServerError() {
        server.status = 500;

        ExplanationResult result = explainer.explain(request);

        assertThat(result.source()).isEqualTo(ExplanationResult.Source.FALLBACK);
        assertThat(result.text()).contains("슬개골 보장");
        assertThat(server.hits.get()).isGreaterThanOrEqualTo(1);
    }

    @Test
    void fallsBackOnTimeout() {
        server.delayMillis = 9000;

        long start = System.nanoTime();
        ExplanationResult result = explainer.explain(request);
        long elapsedMillis = (System.nanoTime() - start) / 1_000_000;

        assertThat(result.source()).isEqualTo(ExplanationResult.Source.FALLBACK);
        assertThat(elapsedMillis).isLessThan(7000);
    }

    @Test
    void usesConfiguredExplainModelAndSystemPromptFile() {
        explainer.explain(request);

        String body = server.requests.getFirst().body();
        assertThat(body).contains("\"model\":\"test-model\"").contains("보험 판매원이 아닙니다");
    }

    @Test
    void fallsBackOnForbiddenPhrase() {
        server.responseText = EvalSupport.GOOD_TEXT + " 지금 가입하세요.";
        assertFallbackWithoutLlmText();
    }

    @Test
    void fallsBackOnUngroundedAmount() {
        server.responseText = EvalSupport.GOOD_TEXT.replace("점수 82로", "월 3만원으로");
        assertFallbackWithoutLlmText();
    }

    @Test
    void fallsBackOnTooLongText() {
        server.responseText = EvalSupport.GOOD_TEXT + " " + "가".repeat(400) + "니다.";
        assertFallbackWithoutLlmText();
    }

    private void assertFallbackWithoutLlmText() {
        ExplanationResult result = explainer.explain(request);

        assertThat(result.source()).isEqualTo(ExplanationResult.Source.FALLBACK);
        assertThat(result.text()).contains("슬개골 보장").doesNotContain("지금 가입하세요").doesNotContain("3만원");
    }
}
