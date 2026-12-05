package com.liquordb.mcp.config;

import com.liquordb.mcp.tool.LiquorMcpTools;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class McpToolsConfig {

    @Bean
    public ToolCallbackProvider liquorToolCallbackProvider(LiquorMcpTools liquorMcpTools) {
        return MethodToolCallbackProvider.builder()
                .toolObjects(liquorMcpTools)
                .build();
    }
}
