package com.liquordb.ai.chat;

import com.liquordb.ai.chat.dto.ChatHistoryMessageDto;
import com.liquordb.ai.chat.dto.ChatRequest;
import com.liquordb.ai.chat.dto.ChatResponse;
import com.liquordb.security.CustomUserDetails;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@Tag(name = "AI Sommelier Chat", description = "RAG + MCP 기반 소믈리에·공지·약관·FAQ 챗봇 API")
@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
public class ChatController {

    private final SommelierChatService sommelierChatService;

    @Operation(
            summary = "소믈리에 챗봇 질문",
            description = "주류 상세 페이지 질문 시 liquorId를 함께 전달하면 해당 주류 정보와 실구매자 리뷰 RAG 결과를 컨텍스트로 답변합니다. 로그인 유저는 대화 내역이 저장되며, 비로그인 유저는 일회용으로 동작합니다."
    )
    @PostMapping
    public ResponseEntity<ChatResponse> chat(
            @Valid @RequestBody ChatRequest request,
            @AuthenticationPrincipal CustomUserDetails user
    ) {
        UUID userId = user != null ? user.id() : null;
        return ResponseEntity.ok(sommelierChatService.chat(request, userId));
    }

    @Operation(
            summary = "내 챗봇 대화 내역 조회",
            description = "로그인한 사용자의 최근 소믈리에 챗봇 대화 내역(최대 100건)을 오래된 순으로 반환합니다."
    )
    @GetMapping("/history")
    public ResponseEntity<List<ChatHistoryMessageDto>> getHistory(
            @AuthenticationPrincipal CustomUserDetails user
    ) {
        return ResponseEntity.ok(sommelierChatService.getHistory(user.id()));
    }

    @Operation(
            summary = "내 챗봇 대화 내역 초기화",
            description = "로그인한 사용자의 소믈리에 챗봇 대화 내역을 모두 삭제합니다."
    )
    @DeleteMapping("/history")
    public ResponseEntity<Void> clearHistory(
            @AuthenticationPrincipal CustomUserDetails user
    ) {
        sommelierChatService.clearHistory(user.id());
        return ResponseEntity.noContent().build();
    }
}
