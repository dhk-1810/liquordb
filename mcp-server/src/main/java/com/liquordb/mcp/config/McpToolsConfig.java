package com.liquordb.mcp.config;

import com.liquordb.mcp.tool.LiquorMcpTools;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * LiquorMcpTools의 @Tool 메서드를 찾아 이름, 설명, 파라미터 스키마를 가진 ToolCallback으로 변환함.
 * 이 Provider를 빈으로 등록하면 Spring AI 자동 설정이 서버 시작 시 MCP 서버에 툴로 등록함.
 * 같은 클래스에 @Tool 메서드를 추가하면 자동 반영되고, 새 툴 클래스는 toolObjects()에 추가해야 함.
 */
@Configuration
public class McpToolsConfig {

    @Bean
    public ToolCallbackProvider liquorToolCallbackProvider(LiquorMcpTools liquorMcpTools) {
        return MethodToolCallbackProvider.builder()
                .toolObjects(liquorMcpTools)
                .build();
    }
}
