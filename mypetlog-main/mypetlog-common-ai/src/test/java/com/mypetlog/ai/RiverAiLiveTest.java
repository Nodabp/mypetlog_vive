package com.mypetlog.ai;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

/**
 * 리버 AI 실호출 1회. 기본 빌드에서는 제외되고 {@code gradlew :mypetlog-common-ai:liveAiTest}로만 실행한다.
 * 키는 환경 변수 RIVER_AI_API_KEY로만 받는다(파일·로그에 남기지 않는다).
 * RIVER_AI_BASE_URL로 base-url 후보(/v1 포함 여부)를 바꿔 본다.
 */
@Tag("live-ai")
@EnabledIfEnvironmentVariable(named = "RIVER_AI_API_KEY", matches = ".+")
class RiverAiLiveTest {

    @Test
    void koreanExplanationFromRiverAi() {
        String baseUrl = System.getenv().getOrDefault("RIVER_AI_BASE_URL", "https://api.river.ai/v1");
        try (ConfigurableApplicationContext ctx = new SpringApplicationBuilder(AiTestApplication.class)
                .web(WebApplicationType.NONE)
                .properties(
                        "com.mypetlog.ai.enabled=true",
                        "com.mypetlog.ai.timeout=60s",
                        "spring.ai.openai.base-url=" + baseUrl,
                        "spring.ai.openai.api-key=" + System.getenv("RIVER_AI_API_KEY"),
                        "spring.ai.openai.chat.options.model=deepseek-ai/DeepSeek-V4.1-Flash",
                        "spring.ai.openai.chat.options.temperature=0.2",
                        "spring.ai.openai.max-retries=0")
                .run()) {
            RecommendationExplainer explainer = ctx.getBean(RecommendationExplainer.class);
            long start = System.nanoTime();
            ExplanationResult result = explainer.explain(new ExplanationRequest("슬개골 보장",
                    List.of("소형견 품종은 슬개골 질환 위험 태그가 있습니다.", "나이는 5세 구간입니다.")));
            long millis = (System.nanoTime() - start) / 1_000_000;
            System.out.println("[live-ai] base-url=" + baseUrl + " source=" + result.source()
                    + " elapsedMs=" + millis + " text=" + result.text());
            assertThat(result.source()).isEqualTo(ExplanationResult.Source.LLM);
            assertThat(result.text()).containsPattern("[가-힣]");
        }
    }
}
