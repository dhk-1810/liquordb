package com.liquordb.ai.chat;

import com.liquordb.ai.chat.dto.ChatRequest;
import com.liquordb.ai.chat.dto.ChatResponse;
import com.liquordb.entity.Liquor;
import com.liquordb.enums.Country;
import com.liquordb.enums.LiquorCategory;
import com.liquordb.repository.liquor.LiquorRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SommelierChatServiceTest {

    @Mock
    private ChatClient chatClient;

    @Mock
    private ChatClient.ChatClientRequestSpec requestSpec;

    @Mock
    private ChatClient.CallResponseSpec callResponseSpec;

    @Mock
    private VectorStore vectorStore;

    @Mock
    private LiquorRepository liquorRepository;

    @Mock
    private ChatMessageRepository chatMessageRepository;

    private SommelierChatService sommelierChatService;

    @BeforeEach
    void setUp() {
        sommelierChatService = new SommelierChatService(chatClient, vectorStore, liquorRepository, chatMessageRepository);
        ReflectionTestUtils.setField(sommelierChatService, "mcpClientEnabled", true);

        when(chatClient.prompt()).thenReturn(requestSpec);
        when(requestSpec.system(anyString())).thenReturn(requestSpec);
        when(requestSpec.user(anyString())).thenReturn(requestSpec);
        when(requestSpec.call()).thenReturn(callResponseSpec);
    }

    @Test
    void chatWithLiquorIdInjectsLiquorInfoAndRetrievedReviews() {
        Liquor whisky = Liquor.create(
                "Talisker 10",
                "탈리스커 10년",
                LiquorCategory.WHISKY,
                1L,
                Country.GB,
                "Talisker",
                45.8,
                null
        );
        ReflectionTestUtils.setField(whisky, "id", 10L);

        Document reviewDoc = new Document(
                "rev-1",
                "주류: 탈리스커 10년\n내용: 탄산수 타서 하이볼로 마시면 후추향과 스모키함이 확 살아납니다.",
                Map.of("docType", "REVIEW", "sourceId", "101", "liquorId", 10L, "title", "하이볼 추천")
        );

        when(liquorRepository.findByIdAndIsDeletedWithTags(10L, false)).thenReturn(Optional.of(whisky));
        when(vectorStore.similaritySearch(any(SearchRequest.class)))
                .thenReturn(List.of(reviewDoc))
                .thenReturn(List.of());
        when(callResponseSpec.content()).thenReturn("실구매자 리뷰에서도 탄산수를 곁들인 하이볼 궁합이 아주 좋다고 평가하고 있습니다.");

        ChatResponse response = sommelierChatService.chat(new ChatRequest("이 위스키 하이볼 만들어 마셔도 괜찮나요?", 10L));

        assertThat(response.answer()).contains("하이볼");
        assertThat(response.mcpToolsEnabled()).isTrue();
        assertThat(response.sources()).hasSize(1);
        assertThat(response.sources().get(0).docType()).isEqualTo("REVIEW");

        ArgumentCaptor<String> userPromptCaptor = ArgumentCaptor.forClass(String.class);
        verify(requestSpec).user(userPromptCaptor.capture());
        assertThat(userPromptCaptor.getValue())
                .contains("탈리스커 10년")
                .contains("탄산수 타서 하이볼로 마시면")
                .contains("이 위스키 하이볼 만들어 마셔도 괜찮나요?");
        verify(vectorStore, times(2)).similaritySearch(any(SearchRequest.class));
    }
}
