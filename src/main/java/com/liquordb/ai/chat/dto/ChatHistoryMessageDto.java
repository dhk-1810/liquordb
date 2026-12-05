package com.liquordb.ai.chat.dto;

import com.liquordb.entity.ChatMessage;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

@Schema(description = "저장된 소믈리에 챗봇 대화 메시지")
public record ChatHistoryMessageDto(
        @Schema(description = "메시지 ID")
        Long id,

        @Schema(description = "발화자 역할 (USER 또는 ASSISTANT)")
        String role,

        @Schema(description = "메시지 내용 (Markdown 원문 포함)")
        String content,

        @Schema(description = "질문 시 참고한 주류 ID (선택)")
        Long liquorId,

        @Schema(description = "생성 시각")
        LocalDateTime createdAt
) {
    public static ChatHistoryMessageDto from(ChatMessage message) {
        return new ChatHistoryMessageDto(
                message.getId(),
                message.getRole().name(),
                message.getContent(),
                message.getLiquorId(),
                message.getCreatedAt()
        );
    }
}
