package com.liquordb.ai.chat.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "답변 생성 시 참고한 RAG 출처 문서")
public record ChatSourceDto(
        @Schema(description = "문서 유형 (REVIEW, NOTICE, TERMS, FAQ)")
        String docType,

        @Schema(description = "원본 식별자")
        String sourceId,

        @Schema(description = "문서 제목")
        String title,

        @Schema(description = "발췌 내용")
        String snippet
) {
}
