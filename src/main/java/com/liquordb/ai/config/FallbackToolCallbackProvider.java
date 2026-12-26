package com.liquordb.ai.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;

/**
 * MCP 서버에서 도구 목록을 가져오지 못하면 빈 목록을 반환해, 챗봇이 도구 없이 답변하게 함.
 * 빈으로 등록하면 Spring AI가 부팅 중에 도구 목록을 조회하므로, AiClientConfig에서 직접 생성해 사용해야 함.
 */
@Slf4j
@RequiredArgsConstructor
public class FallbackToolCallbackProvider implements ToolCallbackProvider {

    private final ToolCallbackProvider delegate;

    @Override
    public ToolCallback[] getToolCallbacks() {
        try {
            return delegate.getToolCallbacks();
        } catch (RuntimeException e) {
            log.warn("Failed to load MCP tools; answering without tools: {}", e.getMessage());
            return new ToolCallback[0];
        }
    }
}
