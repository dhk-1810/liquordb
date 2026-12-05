package com.liquordb.ai.rag;

// 관리자용 RAG 전체 재색인 API의 반환하는 응답 DTO입니다.
public record RagReindexResponse(
        int indexedReviews,
        int indexedNotices,
        int indexedTermsChunks,
        int indexedFaqChunks
) {
}
