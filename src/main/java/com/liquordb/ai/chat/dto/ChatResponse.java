package com.liquordb.ai.chat.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "소믈리에 챗봇 응답")
public record ChatResponse(
        @Schema(description = "소믈리에 답변 내용")
        String answer,

        @Schema(description = "RAG 검색으로 참고한 리뷰/공지/약관/FAQ 출처 목록")
        List<ChatSourceDto> sources,

        @Schema(description = "MCP 서버 도구 연동 활성화 여부")
        boolean mcpToolsEnabled
) {
}
