package com.mypetlog.ai;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

/**
 * 설명 평가 실행기: live=true 사례(최대 5개)를 리버 AI로 1회씩 돌려 규칙 통과율을 출력한다.
 * 기본 빌드 제외. 키는 환경 변수 RIVER_AI_API_KEY로만 받고 출력하지 않는다.
 * 검증기가 거부해 대체 문구가 나온 경우도 실패로 센다(원인은 사유 코드 로그 + 별도 규칙 검사로 확인).
 */
@Tag("live-ai")
@EnabledIfEnvironmentVariable(named = "RIVER_AI_API_KEY", matches = ".+")
class RiverAiEvalLiveTest {

    @Test
    void explanationRulePassRate() {
        List<EvalSupport.Case> cases = EvalSupport.loadCases().stream().filter(EvalSupport.Case::isLive).limit(5).toList();
        ExplanationValidator validator = new ExplanationValidator(new AiProperties.Validation(null, null, null, null, null));
        try (ConfigurableApplicationContext ctx = new SpringApplicationBuilder(AiTestApplication.class)
                .web(WebApplicationType.NONE)
                .properties(
                        "com.mypetlog.ai.enabled=true",
                        "com.mypetlog.ai.timeout=60s",
                        "spring.ai.openai.base-url=https://api.river.ai/v1",
                        "spring.ai.openai.api-key=" + System.getenv("RIVER_AI_API_KEY"),
                        "spring.ai.openai.chat.options.temperature=0.2",
                        "spring.ai.openai.max-retries=0")
                .run()) {
            RecommendationExplainer explainer = ctx.getBean(RecommendationExplainer.class);
            int passed = 0;
            List<String> failed = new ArrayList<>();
            for (EvalSupport.Case c : cases) {
                long start = System.nanoTime();
                ExplanationResult result = explainer.explain(c.request());
                long millis = (System.nanoTime() - start) / 1_000_000;
                List<String> failures = new ArrayList<>();
                if (result.source() != ExplanationResult.Source.LLM) {
                    failures.add("FALLBACK_USED");
                }
                failures.addAll(EvalSupport.check(c, result.text(), validator));
                System.out.println("[live-eval] case=" + c.id() + " source=" + result.source() + " elapsedMs=" + millis
                        + " sentences=" + ExplanationValidator.countSentences(result.text())
                        + " failures=" + failures + "\n    text=" + result.text());
                if (failures.isEmpty()) {
                    passed++;
                } else {
                    failed.add(c.id() + failures);
                }
            }
            System.out.println("[live-eval] passRate=" + passed + "/" + cases.size() + " failed=" + failed);
            assertThat(cases).isNotEmpty();
        }
    }
}
