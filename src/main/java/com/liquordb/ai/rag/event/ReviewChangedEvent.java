package com.liquordb.ai.rag.event;

public record ReviewChangedEvent(
        Long reviewId,
        boolean deleted
) {
}
