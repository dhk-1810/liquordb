package com.liquordb.mcp.dto;

import java.time.LocalDateTime;

// 공지 Tool의 반환 DTO
public record NoticeItem(
        Long id,
        String title,
        String content,
        boolean pinned,
        LocalDateTime createdAt
) {
}
