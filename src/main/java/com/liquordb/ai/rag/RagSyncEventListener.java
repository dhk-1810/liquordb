package com.liquordb.ai.rag;

import com.liquordb.ai.rag.event.NoticeChangedEvent;
import com.liquordb.ai.rag.event.ReviewChangedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
public class RagSyncEventListener {

    private final VectorSyncService vectorSyncService;

    @Async("ragTaskExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleReviewChanged(ReviewChangedEvent event) {
        try {
            if (event.deleted()) {
                vectorSyncService.deleteReview(event.reviewId());
            } else {
                vectorSyncService.syncReview(event.reviewId());
            }
        } catch (Exception e) {
            log.warn("Failed to sync review {} to vector store (deleted={}): {}",
                    event.reviewId(), event.deleted(), e.getMessage());
        }
    }

    @Async("ragTaskExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleNoticeChanged(NoticeChangedEvent event) {
        try {
            if (event.deleted()) {
                vectorSyncService.deleteNotice(event.noticeId());
            } else {
                vectorSyncService.syncNotice(event.noticeId());
            }
        } catch (Exception e) {
            log.warn("Failed to sync notice {} to vector store (deleted={}): {}",
                    event.noticeId(), event.deleted(), e.getMessage());
        }
    }
}
