package com.mypetlog.ai;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.DisposableBean;

/** Spring AI {@link ChatClient} 기반 구현. 오류·타임아웃·빈 응답이면 고정 문구로 대체한다. */
public class ChatClientRecommendationExplainer implements RecommendationExplainer, DisposableBean {

    private static final Logger log = LoggerFactory.getLogger(ChatClientRecommendationExplainer.class);

    private final ChatClient chatClient;
    private final AiProperties properties;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    public ChatClientRecommendationExplainer(ChatClient chatClient, AiProperties properties) {
        this.chatClient = chatClient;
        this.properties = properties;
    }

    @Override
    public ExplanationResult explain(ExplanationRequest request) {
        CompletableFuture<String> call = CompletableFuture.supplyAsync(() -> callModel(request), executor);
        try {
            String text = call.get(properties.timeout().toMillis(), TimeUnit.MILLISECONDS);
            if (text != null && !text.isBlank()) {
                return new ExplanationResult(text.strip(), ExplanationResult.Source.LLM);
            }
            log.warn("AI explanation was empty; using fallback");
        } catch (TimeoutException e) {
            call.cancel(true);
            log.warn("AI explanation timed out after {}; using fallback", properties.timeout());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            call.cancel(true);
        } catch (ExecutionException | RuntimeException e) {
            // 요청 헤더·키가 로그에 남지 않도록 예외 클래스 이름만 기록한다.
            Throwable cause = e.getCause() != null ? e.getCause() : e;
            log.warn("AI explanation failed ({}); using fallback", cause.getClass().getSimpleName());
        }
        return new FallbackRecommendationExplainer().explain(request);
    }

    private String callModel(ExplanationRequest request) {
        StringBuilder user = new StringBuilder("대상: ").append(request.subject()).append("\n근거:\n");
        request.evidences().forEach(e -> user.append("- ").append(e).append('\n'));
        return chatClient.prompt()
                .system(properties.systemPrompt())
                .user(user.toString())
                .call()
                .content();
    }

    @Override
    public void destroy() {
        executor.shutdownNow();
    }
}
