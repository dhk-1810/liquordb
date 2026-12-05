package com.liquordb.ai.chat.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "소믈리에 챗봇 질문 요청")
public record ChatRequest(
        @Schema(description = "사용자 질문", example = "이 위스키 하이볼 만들어 마셔도 괜찮나요?")
        @NotBlank(message = "질문 내용은 비어 있을 수 없습니다.")
        @Size(max = 1000, message = "질문은 최대 1000자까지 입력할 수 있습니다.")
        String message,

        @Schema(description = "현재 보고 있는 주류 상세 페이지의 주류 ID (선택)", example = "1")
        Long liquorId
) {
}
