package com.liquordb.ai.rag;

import com.liquordb.entity.Liquor;
import com.liquordb.entity.Notice;
import com.liquordb.entity.Review;
import com.liquordb.entity.ReviewTag;
import com.liquordb.repository.notice.NoticeRepository;
import com.liquordb.repository.review.ReviewRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class VectorSyncService {

    private static final String TERMS_RESOURCE_PATH = "knowledge/terms.txt";
    private static final String FAQ_RESOURCE_PATH = "knowledge/faq.txt";

    private final VectorStore vectorStore;
    private final ReviewRepository reviewRepository;
    private final NoticeRepository noticeRepository;

    @Value("${liquordb.ai.rag-sync-enabled:false}")
    private boolean ragSyncEnabled;

    @Transactional(readOnly = true)
    public void syncReview(Long reviewId) {
        if (!ragSyncEnabled) {
            return;
        }
        reviewRepository.findByIdActiveWithLiquorAndTags(reviewId, Review.ReviewStatus.ACTIVE)
                .ifPresentOrElse(
                        review -> {
                            Document document = toReviewDocument(review);
                            vectorStore.add(List.of(document));
                            log.info("Synced review {} to Qdrant (docId={})", reviewId, document.getId());
                        },
                        () -> deleteReview(reviewId));
    }

    public void deleteReview(Long reviewId) {
        if (!ragSyncEnabled) {
            return;
        }
        String docId = deterministicId(RagDocumentType.REVIEW, String.valueOf(reviewId));
        vectorStore.delete(List.of(docId));
        log.info("Deleted review {} from Qdrant (docId={})", reviewId, docId);
    }

    @Transactional(readOnly = true)
    public void syncNotice(Long noticeId) {
        if (!ragSyncEnabled) {
            return;
        }
        noticeRepository.findByIdAndIsDeleted(noticeId, false)
                .ifPresentOrElse(
                        notice -> {
                            Document document = toNoticeDocument(notice);
                            vectorStore.add(List.of(document));
                            log.info("Synced notice {} to Qdrant (docId={})", noticeId, document.getId());
                        },
                        () -> deleteNotice(noticeId));
    }

    public void deleteNotice(Long noticeId) {
        if (!ragSyncEnabled) {
            return;
        }
        String docId = deterministicId(RagDocumentType.NOTICE, String.valueOf(noticeId));
        vectorStore.delete(List.of(docId));
        log.info("Deleted notice {} from Qdrant (docId={})", noticeId, docId);
    }

    @Transactional(readOnly = true)
    public RagReindexResponse reindexAll() {
        List<Document> reviewDocs = reviewRepository.findAllActiveWithLiquorAndTags(Review.ReviewStatus.ACTIVE)
                .stream()
                .map(this::toReviewDocument)
                .toList();

        List<Document> noticeDocs = noticeRepository.findAllByIsDeletedFalse()
                .stream()
                .map(this::toNoticeDocument)
                .toList();

        List<Document> termsDocs = loadStaticDocuments(TERMS_RESOURCE_PATH, RagDocumentType.TERMS, "이용약관");
        List<Document> faqDocs = loadStaticDocuments(FAQ_RESOURCE_PATH, RagDocumentType.FAQ, "자주 묻는 질문(FAQ)");

        addInBatches(reviewDocs, 50);
        addInBatches(noticeDocs, 50);
        addInBatches(termsDocs, 50);
        addInBatches(faqDocs, 50);

        log.info("RAG reindex completed: reviews={}, notices={}, terms={}, faq={}",
                reviewDocs.size(), noticeDocs.size(), termsDocs.size(), faqDocs.size());

        return new RagReindexResponse(
                reviewDocs.size(),
                noticeDocs.size(),
                termsDocs.size(),
                faqDocs.size());
    }

    private Document toReviewDocument(Review review) {
        Liquor liquor = review.getLiquor();
        String liquorName = liquor.getNameKo() != null && !liquor.getNameKo().isBlank()
                ? liquor.getNameKo() + " (" + liquor.getName() + ")"
                : liquor.getName();

        String tagsText = review.getReviewTags() == null ? ""
                : review.getReviewTags().stream()
                        .map(ReviewTag::getTag)
                        .map(tag -> "#" + tag.getName())
                        .distinct()
                        .collect(Collectors.joining(" "));

        StringBuilder content = new StringBuilder();
        content.append("주류: ").append(liquorName).append('\n');
        content.append("평점: ").append(review.getRating()).append("/5\n");
        content.append("제목: ").append(review.getTitle()).append('\n');
        content.append("내용: ").append(review.getContent());
        if (!tagsText.isBlank()) {
            content.append("\n태그: ").append(tagsText);
        }

        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("docType", RagDocumentType.REVIEW.name());
        metadata.put("sourceId", String.valueOf(review.getId()));
        metadata.put("liquorId", liquor.getId());
        metadata.put("liquorName", liquorName);
        metadata.put("rating", review.getRating());
        metadata.put("title", review.getTitle());

        String docId = deterministicId(RagDocumentType.REVIEW, String.valueOf(review.getId()));
        return new Document(docId, content.toString(), metadata);
    }

    private Document toNoticeDocument(Notice notice) {
        String content = "[공지사항] " + notice.getTitle() + "\n" + notice.getContent();

        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("docType", RagDocumentType.NOTICE.name());
        metadata.put("sourceId", String.valueOf(notice.getId()));
        metadata.put("title", notice.getTitle());
        metadata.put("pinned", notice.isPinned());

        String docId = deterministicId(RagDocumentType.NOTICE, String.valueOf(notice.getId()));
        return new Document(docId, content, metadata);
    }

    private List<Document> loadStaticDocuments(String classpathLocation, RagDocumentType type, String label) {
        ClassPathResource resource = new ClassPathResource(classpathLocation);
        if (!resource.exists()) {
            log.warn("Static knowledge file not found: {}", classpathLocation);
            return List.of();
        }
        try {
            String raw = resource.getContentAsString(StandardCharsets.UTF_8);
            String[] sections = raw.split("\\R\\s*\\R+");
            List<Document> docs = new ArrayList<>();
            int idx = 0;
            for (String section : sections) {
                String trimmed = section.trim();
                if (trimmed.isEmpty()) {
                    continue;
                }
                String firstLine = trimmed.lines().findFirst().orElse(label);
                Map<String, Object> metadata = new LinkedHashMap<>();
                metadata.put("docType", type.name());
                metadata.put("sourceId", classpathLocation + "#" + idx);
                metadata.put("title", firstLine);

                String docId = deterministicId(type, classpathLocation + "#" + idx);
                docs.add(new Document(docId, "[" + label + "]\n" + trimmed, metadata));
                idx++;
            }
            return docs;
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read static knowledge file: " + classpathLocation, e);
        }
    }

    private void addInBatches(List<Document> documents, int batchSize) {
        for (int i = 0; i < documents.size(); i += batchSize) {
            int end = Math.min(i + batchSize, documents.size());
            vectorStore.add(documents.subList(i, end));
        }
    }

    public static String deterministicId(RagDocumentType type, String key) {
        return UUID.nameUUIDFromBytes((type.name() + ":" + key).getBytes(StandardCharsets.UTF_8)).toString();
    }
}
