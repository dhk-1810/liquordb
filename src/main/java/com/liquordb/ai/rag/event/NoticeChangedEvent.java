package com.liquordb.ai.rag.event;

public record NoticeChangedEvent(
        Long noticeId,
        boolean deleted
) {
}
