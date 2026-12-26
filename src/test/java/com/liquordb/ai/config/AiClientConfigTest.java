package com.liquordb.ai.config;

import org.junit.jupiter.api.Test;
import org.springframework.ai.model.ModelOptionsUtils;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.ai.tool.execution.ToolExecutionException;

import static org.assertj.core.api.Assertions.assertThat;

class AiClientConfigTest {

    @Test
    void convertsToolFailureToJson() {
        ToolDefinition definition = ToolDefinition.builder()
                .name("getPopularLiquors")
                .description("인기 랭킹 조회")
                .inputSchema("{}")
                .build();
        ToolExecutionException exception = new ToolExecutionException(
                definition, new RuntimeException("HTTP connect \"timed out\""));

        String result = new AiClientConfig().toolExecutionExceptionProcessor().process(exception);

        assertThat(ModelOptionsUtils.jsonToMap(result)).containsEntry("error", "HTTP connect \"timed out\"");
    }
}
