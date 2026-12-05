package com.liquordb.ai.chat;

import com.liquordb.ai.chat.dto.ChatRequest;
import com.liquordb.ai.chat.dto.ChatResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "AI Sommelier Chat", description = "RAG + MCP 기반 소믈리에·공지·약관·FAQ 챗봇 API")
@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
public class ChatController {

    private final SommelierChatService sommelierChatService;

    @Operation(
            summary = "소믈리에 챗봇 질문",
            description = "주류 상세 페이지 질문 시 liquorId를 함께 전달하면 해당 주류 정보와 실구매자 리뷰 RAG 결과를 컨텍스트로 답변합니다. 일반 주류 추천/검색/최신 공지는 MCP 도구를 활용합니다."
    )
    @PostMapping
    public ResponseEntity<ChatResponse> chat(@Valid @RequestBody ChatRequest request) {
        return ResponseEntity.ok(sommelierChatService.chat(request));
    }
}
