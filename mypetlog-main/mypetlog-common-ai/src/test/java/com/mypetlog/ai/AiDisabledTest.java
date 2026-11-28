package com.mypetlog.ai;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/** 키·모델 설정이 전혀 없는 기본 상태에서 컨텍스트가 뜨고 고정 문구만 반환한다. */
@SpringBootTest(classes = AiTestApplication.class)
class AiDisabledTest {

    @Autowired
    RecommendationExplainer explainer;

    @Test
    void usesFallbackWhenDisabledByDefault() {
        ExplanationResult result = explainer.explain(
                new ExplanationRequest("치과 보장", List.of("나이가 7세 이상이라 치과 보장 중요도가 높습니다.")));

        assertThat(explainer).isInstanceOf(FallbackRecommendationExplainer.class);
        assertThat(result.source()).isEqualTo(ExplanationResult.Source.FALLBACK);
        assertThat(result.text()).contains("치과 보장").contains("7세");
    }
}
