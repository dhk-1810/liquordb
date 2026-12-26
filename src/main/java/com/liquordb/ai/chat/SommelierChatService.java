package com.liquordb.ai.chat;

import com.liquordb.ai.chat.dto.ChatHistoryMessageDto;
import com.liquordb.ai.chat.dto.ChatRequest;
import com.liquordb.ai.chat.dto.ChatResponse;
import com.liquordb.ai.chat.dto.ChatSourceDto;
import com.liquordb.ai.rag.RagDocumentType;
import com.liquordb.entity.ChatMessage;
import com.liquordb.entity.Liquor;
import com.liquordb.entity.LiquorTag;
import com.liquordb.entity.liquordetail.BeerDetail;
import com.liquordb.entity.liquordetail.CocktailDetail;
import com.liquordb.entity.liquordetail.LiquorDetail;
import com.liquordb.entity.liquordetail.WhiskyDetail;
import com.liquordb.entity.liquordetail.WineDetail;
import com.liquordb.exception.liquor.LiquorNotFoundException;
import com.liquordb.repository.liquor.LiquorRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.Filter;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class SommelierChatService {

    private static final int REVIEW_TOP_K = 5;
    private static final double REVIEW_SIMILARITY_THRESHOLD = 0.55;
    private static final int POLICY_TOP_K = 3;
    private static final double POLICY_SIMILARITY_THRESHOLD = 0.78;
    private static final int SNIPPET_MAX_LENGTH = 140;

    private static final String SYSTEM_PROMPT = """
            당신은 주류 데이터베이스 플랫폼 'LiquorDB'의 전담 AI 소믈리에입니다.
            항상 정중하고 친근한 소믈리에 어투(한국어 존댓말)로 답변하세요.

            [답변 원칙]
            1. 주류 상세 페이지 질문에서는 함께 제공된 [현재 주류 정보]와 [실구매자 리뷰 컨텍스트]를 최우선 근거로 답변하세요.
            2. 실구매자 리뷰에 하이볼, 탄산수, 니트, 온더락, 안주 페어링 등의 의견이 있다면 실제 리뷰 분위기를 자연스럽게 녹여서 설명하세요.
            3. 리뷰에 근거가 없는 내용을 실구매자 후기인 것처럼 지어내지 마세요. 관련 리뷰가 부족할 경우 "등록된 리뷰에는 직접적인 언급이 적지만, 이 주류의 도수·스타일 기준으로 말씀드리면..."처럼 명확히 구분하세요.
            4. 다른 주류 검색, 조건별 추천, 비교, 인기 랭킹, 최신 공지사항 목록이 필요한 질문이라면 연결된 MCP 도구(searchLiquors, getLiquorDetail, getPopularLiquors, getRecentNotices)를 호출해 정확한 DB 데이터를 바탕으로 답변하세요.
            5. 공지사항, 이용약관, FAQ 관련 질문은 제공된 [서비스 문서 컨텍스트]와 공지 도구를 기준으로 정확히 안내하세요.
            6. 필요한 도구를 사용할 수 없거나 호출에 실패했다면 검색 결과나 랭킹을 지어내지 말고, 지금은 해당 정보를 조회할 수 없다고 안내하세요.
            """;

    private final ChatClient sommelierChatClient;
    private final VectorStore vectorStore;
    private final LiquorRepository liquorRepository;
    private final ChatMessageRepository chatMessageRepository;

    @Value("${spring.ai.mcp.client.enabled}")
    private boolean mcpClientEnabled;

    public ChatResponse chat(ChatRequest request) {
        return chat(request, null);
    }

    public ChatResponse chat(ChatRequest request, UUID userId) {
        String liquorContext = null;
        List<Document> reviewDocs = List.of();

        if (request.liquorId() != null) {
            Liquor liquor = liquorRepository.findByIdAndIsDeletedWithTags(request.liquorId(), false)
                    .orElseThrow(() -> new LiquorNotFoundException(request.liquorId()));
            liquorContext = formatLiquorContext(liquor);
            reviewDocs = retrieveLiquorReviews(request.message(), request.liquorId());
        }

        List<Document> policyDocs = retrievePolicyDocuments(request.message());

        List<Document> allRetrieved = new ArrayList<>();
        allRetrieved.addAll(reviewDocs);
        allRetrieved.addAll(policyDocs);

        String userPrompt = buildUserPrompt(request.message(), liquorContext, reviewDocs, policyDocs);

        String answer = sommelierChatClient.prompt()
                .system(SYSTEM_PROMPT)
                .user(userPrompt)
                .call()
                .content();

        if (userId != null) {
            String safeAnswer = answer != null ? answer : "";
            chatMessageRepository.saveAll(List.of(
                    ChatMessage.ofUser(userId, request.message(), request.liquorId()),
                    ChatMessage.ofAssistant(userId, safeAnswer, request.liquorId())
            ));
        }

        List<ChatSourceDto> sources = allRetrieved.stream()
                .map(this::toSourceDto)
                .toList();

        return new ChatResponse(answer, sources, mcpClientEnabled);
    }

    @Transactional(readOnly = true)
    public List<ChatHistoryMessageDto> getHistory(UUID userId) {
        List<ChatMessage> recentDesc = new ArrayList<>(chatMessageRepository.findTop100ByUserIdOrderByIdDesc(userId));
        Collections.reverse(recentDesc);
        return recentDesc.stream()
                .map(ChatHistoryMessageDto::from)
                .toList();
    }

    @Transactional
    public void clearHistory(UUID userId) {
        chatMessageRepository.deleteAllByUserId(userId);
    }

    private List<Document> retrieveLiquorReviews(String query, Long liquorId) {
        FilterExpressionBuilder builder = new FilterExpressionBuilder();
        Filter.Expression filter = builder.and(
                builder.eq("docType", RagDocumentType.REVIEW.name()),
                builder.eq("liquorId", liquorId)
        ).build();

        return safeSimilaritySearch(
                SearchRequest.builder()
                        .query(query)
                        .topK(REVIEW_TOP_K)
                        .similarityThreshold(REVIEW_SIMILARITY_THRESHOLD)
                        .filterExpression(filter)
                        .build(),
                "liquor reviews (liquorId=" + liquorId + ")"
        );
    }

    private List<Document> retrievePolicyDocuments(String query) {
        FilterExpressionBuilder builder = new FilterExpressionBuilder();
        Filter.Expression filter = builder.in(
                "docType",
                RagDocumentType.NOTICE.name(),
                RagDocumentType.TERMS.name(),
                RagDocumentType.FAQ.name()
        ).build();

        return safeSimilaritySearch(
                SearchRequest.builder()
                        .query(query)
                        .topK(POLICY_TOP_K)
                        .similarityThreshold(POLICY_SIMILARITY_THRESHOLD)
                        .filterExpression(filter)
                        .build(),
                "policy/notice/faq documents"
        );
    }

    private List<Document> safeSimilaritySearch(SearchRequest searchRequest, String label) {
        try {
            List<Document> results = vectorStore.similaritySearch(searchRequest);
            return results != null ? results : List.of();
        } catch (Exception e) {
            log.warn("Vector search failed for {}: {}", label, e.getMessage());
            return List.of();
        }
    }

    private String buildUserPrompt(
            String question,
            String liquorContext,
            List<Document> reviewDocs,
            List<Document> policyDocs
    ) {
        StringBuilder sb = new StringBuilder();

        if (liquorContext != null) {
            sb.append("[현재 주류 정보]\n").append(liquorContext).append("\n\n");
        }

        if (!reviewDocs.isEmpty()) {
            sb.append("[실구매자 리뷰 컨텍스트]\n");
            for (int i = 0; i < reviewDocs.size(); i++) {
                sb.append(i + 1).append(") ").append(reviewDocs.get(i).getText()).append("\n---\n");
            }
            sb.append('\n');
        } else if (liquorContext != null) {
            sb.append("[실구매자 리뷰 컨텍스트]\n관련된 실구매자 리뷰 조각이 검색되지 않았습니다.\n\n");
        }

        if (!policyDocs.isEmpty()) {
            sb.append("[서비스 문서 컨텍스트 (공지/약관/FAQ)]\n");
            for (int i = 0; i < policyDocs.size(); i++) {
                sb.append(i + 1).append(") ").append(policyDocs.get(i).getText()).append("\n---\n");
            }
            sb.append('\n');
        }

        sb.append("[사용자 질문]\n").append(question);
        return sb.toString();
    }

    private String formatLiquorContext(Liquor liquor) {
        StringBuilder sb = new StringBuilder();
        sb.append("- ID: ").append(liquor.getId()).append('\n');
        sb.append("- 이름: ").append(liquor.getName());
        if (liquor.getNameKo() != null && !liquor.getNameKo().isBlank()) {
            sb.append(" (").append(liquor.getNameKo()).append(')');
        }
        sb.append('\n');
        sb.append("- 주종: ").append(liquor.getCategory()).append('\n');
        sb.append("- 제조국/제조사: ").append(liquor.getCountry()).append(" / ").append(liquor.getManufacturer()).append('\n');
        sb.append("- 도수(ABV): ").append(liquor.getAbv()).append("%\n");
        sb.append("- 평균 평점: ").append(liquor.getAverageRating())
                .append(" (리뷰 ").append(liquor.getReviewCount()).append("건)\n");
        if (liquor.isDiscontinued()) {
            sb.append("- 상태: 단종됨\n");
        }

        String tags = liquor.getLiquorTags().stream()
                .map(LiquorTag::getTag)
                .map(tag -> "#" + tag.getName())
                .distinct()
                .collect(Collectors.joining(" "));
        if (!tags.isBlank()) {
            sb.append("- 태그: ").append(tags).append('\n');
        }

        LiquorDetail detail = liquor.getDetail();
        if (detail instanceof WhiskyDetail whisky) {
            if (whisky.getCaskType() != null) {
                sb.append("- 캐스크: ").append(whisky.getCaskType()).append('\n');
            }
            if (whisky.getAge() != null) {
                sb.append("- 숙성 연수: ").append(whisky.getAge()).append("년\n");
            }
        } else if (detail instanceof WineDetail wine) {
            if (wine.getGrapeVariety() != null) {
                sb.append("- 포도 품종: ").append(wine.getGrapeVariety()).append('\n');
            }
            if (wine.getRegion() != null) {
                sb.append("- 산지: ").append(wine.getRegion()).append('\n');
            }
            if (wine.getVintage() != null) {
                sb.append("- 빈티지: ").append(wine.getVintage()).append('\n');
            }
        } else if (detail instanceof BeerDetail beer) {
            if (beer.getMalts() != null) {
                sb.append("- 몰트: ").append(beer.getMalts()).append('\n');
            }
            if (beer.getHops() != null) {
                sb.append("- 홉: ").append(beer.getHops()).append('\n');
            }
            if (beer.getIbu() != null) {
                sb.append("- IBU: ").append(beer.getIbu()).append('\n');
            }
        } else if (detail instanceof CocktailDetail cocktail) {
            if (cocktail.getGlass() != null) {
                sb.append("- 글라스: ").append(cocktail.getGlass()).append('\n');
            }
            if (cocktail.getIngredients() != null) {
                sb.append("- 재료: ").append(cocktail.getIngredients()).append('\n');
            }
        }

        return sb.toString().trim();
    }

    private ChatSourceDto toSourceDto(Document doc) {
        Map<String, Object> metadata = doc.getMetadata();
        String docType = String.valueOf(metadata.getOrDefault("docType", "UNKNOWN"));
        String sourceId = String.valueOf(metadata.getOrDefault("sourceId", doc.getId()));
        String title = String.valueOf(metadata.getOrDefault("title", ""));
        String text = doc.getText() != null ? doc.getText().replaceAll("\\s+", " ").trim() : "";
        String snippet = text.length() > SNIPPET_MAX_LENGTH
                ? text.substring(0, SNIPPET_MAX_LENGTH) + "..."
                : text;
        return new ChatSourceDto(docType, sourceId, title, snippet);
    }
}
