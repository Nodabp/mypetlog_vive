package com.mypetlog.mypetlogapi.chat.realtime;

import com.mypetlog.common.core.config.FrontProperties;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.converter.JacksonJsonMessageConverter;
import org.springframework.messaging.converter.MessageConverter;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

/**
 * 마켓 채팅 실시간 전송. 순수 WebSocket 위 STOMP, 인메모리 단순 브로커(단일 인스턴스 전제).
 * 다중 인스턴스로 늘리면 외부 브로커 릴레이로 바꿔야 한다.
 */
@Configuration
@EnableWebSocketMessageBroker
@RequiredArgsConstructor
public class MarketChatWebSocketConfig implements WebSocketMessageBrokerConfigurer {
    private final FrontProperties front;
    private final MarketChatStompInterceptor interceptor;
    private final JsonMapper jsonMapper;

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        // 브라우저는 핸드셰이크에 Authorization 헤더를 붙일 수 없으므로 인증은 CONNECT 프레임에서 한다.
        registry.addEndpoint(MarketChatRealtime.ENDPOINT).setAllowedOrigins(front.getUrl());
    }

    /**
     * 브로커 하트비트 전용. 빈으로 등록하면 @Scheduled 기본 스케줄러 선택에 끼어들 수 있어 내부에 두고 종료 시 정리한다.
     */
    private final ThreadPoolTaskScheduler heartbeat = heartbeatScheduler();

    private static ThreadPoolTaskScheduler heartbeatScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(1);
        scheduler.setThreadNamePrefix("chat-heartbeat-");
        scheduler.setDaemon(true);
        scheduler.initialize();
        return scheduler;
    }

    @PreDestroy
    void shutdownHeartbeat() {
        heartbeat.shutdown();
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/topic", "/queue")
                .setHeartbeatValue(new long[]{10_000, 10_000})
                .setTaskScheduler(heartbeat);
        // 서버가 처리하는 SEND 목적지는 없다. 인터셉터가 SEND를 모두 거부한다.
        registry.setApplicationDestinationPrefixes("/app");
        registry.setUserDestinationPrefix("/user");
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(interceptor);
    }

    @Override
    public boolean configureMessageConverters(List<MessageConverter> converters) {
        // REST 응답과 같은 날짜·필드 형식을 쓰도록 애플리케이션 JsonMapper를 공유한다.
        converters.add(new JacksonJsonMessageConverter(jsonMapper));
        return false;
    }
}
