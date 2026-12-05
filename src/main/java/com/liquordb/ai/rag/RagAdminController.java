package com.liquordb.ai.rag;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "AI RAG Admin", description = "벡터 DB(Qdrant) 인덱싱 관리 API")
@RestController
@RequestMapping("/api/admin/rag")
@RequiredArgsConstructor
public class RagAdminController {

    private final VectorSyncService vectorSyncService;

    @Operation(summary = "전체 RAG 문서 재인덱싱", description = "활성 리뷰, 공지사항, 약관, FAQ를 Qdrant 벡터 DB에 일괄 동기화합니다.")
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/reindex")
    public ResponseEntity<RagReindexResponse> reindexAll() {
        return ResponseEntity.ok(vectorSyncService.reindexAll());
    }
}
