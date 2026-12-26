package com.liquordb.ai.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.model.ModelOptionsUtils;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.execution.ToolExecutionExceptionProcessor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;
import java.util.Map;

@Slf4j
@Configuration
public class AiClientConfig {

    @Bean
    public ChatClient sommelierChatClient(
            ChatClient.Builder chatClientBuilder,
            ObjectProvider<ToolCallbackProvider> toolCallbackProviders
    ) {
        List<ToolCallbackProvider> providers = toolCallbackProviders.orderedStream()
                .<ToolCallbackProvider>map(FallbackToolCallbackProvider::new)
                .toList();
        if (!providers.isEmpty()) {
            log.info("Registering {} MCP/Tool callback provider(s) to sommelierChatClient", providers.size());
            chatClientBuilder.defaultToolCallbacks(providers.toArray(new ToolCallbackProvider[0]));
        } else {
            log.info("No MCP ToolCallbackProvider found; sommelierChatClient initialized without MCP tools");
        }
        return chatClientBuilder.build();
    }

    /**
     * 도구 호출이 실패하면 에러를 JSON으로 바꿔 LLM에 전달함.
     * Spring AI 기본 구현은 일반 문자열을 반환하는데, Gemini 모듈이 이를 JSON으로 파싱하다 실패해 챗봇 요청이 500이 됨.
     */
    @Bean
    public ToolExecutionExceptionProcessor toolExecutionExceptionProcessor() {
        return exception -> {
            log.warn("Tool call failed: tool={}, message={}", exception.getToolDefinition().name(), exception.getMessage());
            return ModelOptionsUtils.toJsonString(Map.of("error", String.valueOf(exception.getMessage())));
        };
    }
}
