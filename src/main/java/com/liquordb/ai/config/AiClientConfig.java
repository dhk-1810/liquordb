package com.liquordb.ai.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Slf4j
@Configuration
public class AiClientConfig {

    @Bean
    public ChatClient sommelierChatClient(
            ChatClient.Builder chatClientBuilder,
            ObjectProvider<ToolCallbackProvider> toolCallbackProviders
    ) {
        List<ToolCallbackProvider> providers = toolCallbackProviders.orderedStream().toList();
        if (!providers.isEmpty()) {
            log.info("Registering {} MCP/Tool callback provider(s) to sommelierChatClient", providers.size());
            chatClientBuilder.defaultToolCallbacks(providers.toArray(new ToolCallbackProvider[0]));
        } else {
            log.info("No MCP ToolCallbackProvider found; sommelierChatClient initialized without MCP tools");
        }
        return chatClientBuilder.build();
    }
}
