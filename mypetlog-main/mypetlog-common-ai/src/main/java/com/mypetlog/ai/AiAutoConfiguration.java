package com.mypetlog.ai;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.core.io.ResourceLoader;

@AutoConfiguration(afterName = "org.springframework.ai.model.chat.client.autoconfigure.ChatClientAutoConfiguration")
@EnableConfigurationProperties(AiProperties.class)
public class AiAutoConfiguration {

    /** 기본값: LLM 비활성. 키·모델 설정 없이도 컨텍스트가 뜬다. */
    @Bean
    @ConditionalOnMissingBean(RecommendationExplainer.class)
    @ConditionalOnProperty(name = "com.mypetlog.ai.enabled", havingValue = "false", matchIfMissing = true)
    RecommendationExplainer fallbackRecommendationExplainer() {
        return new FallbackRecommendationExplainer();
    }

    @Bean
    @ConditionalOnMissingBean(RecommendationExplainer.class)
    @ConditionalOnProperty(name = "com.mypetlog.ai.enabled", havingValue = "true")
    @ConditionalOnBean(ChatClient.Builder.class)
    RecommendationExplainer chatClientRecommendationExplainer(ChatClient.Builder builder, AiProperties properties,
                                                              ResourceLoader resourceLoader) {
        String systemPrompt = ExplanationPrompts.loadSystemPrompt(resourceLoader.getResource(properties.explainPrompt()));
        return new ChatClientRecommendationExplainer(builder.build(), properties, systemPrompt);
    }
}
