package com.mypetlog.ai;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

/** spring.ai.openai.base-url에 /v1 유무에 따라 실제 요청 경로가 어떻게 달라지는지 기록한다. */
class BaseUrlPathTest {

    private String requestPathFor(String baseUrlSuffix) throws IOException {
        try (FakeOpenAiServer server = new FakeOpenAiServer();
             ConfigurableApplicationContext ctx = new SpringApplicationBuilder(AiTestApplication.class)
                     .web(org.springframework.boot.WebApplicationType.NONE)
                     .properties(
                             "com.mypetlog.ai.enabled=true",
                             "spring.ai.openai.api-key=test-key-not-real",
                             "spring.ai.openai.chat.options.model=test-model",
                             "spring.ai.openai.max-retries=0",
                             "spring.ai.openai.base-url=" + server.baseUrl() + baseUrlSuffix)
                     .run()) {
            ctx.getBean(RecommendationExplainer.class)
                    .explain(new ExplanationRequest("x", List.of("y")));
            return server.requests.isEmpty() ? "(no request)" : server.requests.getFirst().path();
        }
    }

    @Test
    void baseUrlWithV1UsesChatCompletionsUnderV1() throws IOException {
        assertThat(requestPathFor("/v1")).isEqualTo("/v1/chat/completions");
    }

    @Test
    void baseUrlWithoutV1RecordedForDecision() throws IOException {
        String path = requestPathFor("");
        System.out.println("[base-url-without-v1] request path = " + path);
        assertThat(path).isIn("/chat/completions", "/v1/chat/completions");
    }
}
