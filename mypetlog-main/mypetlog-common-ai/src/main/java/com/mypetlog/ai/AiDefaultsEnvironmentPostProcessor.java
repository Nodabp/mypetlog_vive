package com.mypetlog.ai;

import java.util.HashMap;
import java.util.Map;

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * Spring AI OpenAI 스타터는 채팅 외에 음성·이미지·임베딩·모더레이션 모델 빈도 만들고, API 키가 없으면 기동에 실패한다.
 * 이 모듈은 채팅만 쓰므로 나머지는 항상 끄고, 채팅 모델도 {@code com.mypetlog.ai.enabled=true}일 때만 켠다.
 * 가장 낮은 우선순위의 기본값이므로 애플리케이션 설정이 있으면 그쪽이 이긴다.
 */
public class AiDefaultsEnvironmentPostProcessor implements EnvironmentPostProcessor {

    static final String SOURCE_NAME = "mypetlogAiDefaults";

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        boolean enabled = environment.getProperty("com.mypetlog.ai.enabled", Boolean.class, false);
        Map<String, Object> defaults = new HashMap<>();
        defaults.put("spring.ai.model.chat", enabled ? "openai" : "none");
        defaults.put("spring.ai.model.embedding", "none");
        defaults.put("spring.ai.model.image", "none");
        defaults.put("spring.ai.model.audio.speech", "none");
        defaults.put("spring.ai.model.audio.transcription", "none");
        defaults.put("spring.ai.model.moderation", "none");
        environment.getPropertySources().addLast(new MapPropertySource(SOURCE_NAME, defaults));
    }
}
