package com.liquordb.ai.config;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.BatchingStrategy;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingOptions;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CachingEmbeddingModelTest {

    @Mock
    private EmbeddingModel delegate;

    private CachingEmbeddingModel cachingEmbeddingModel;

    @BeforeEach
    void setUp() {
        cachingEmbeddingModel = new CachingEmbeddingModel(delegate, 200, Duration.ofMinutes(1));
    }

    @Test
    void sameTextIsEmbeddedOnlyOnce() {
        when(delegate.embed("이 술 단맛 어때?")).thenReturn(new float[]{0.1f, 0.2f});

        float[] first = cachingEmbeddingModel.embed("이 술 단맛 어때?");
        float[] second = cachingEmbeddingModel.embed("이 술 단맛 어때?");

        assertThat(first).containsExactly(0.1f, 0.2f);
        assertThat(second).containsExactly(0.1f, 0.2f);
        verify(delegate, times(1)).embed("이 술 단맛 어때?");
    }

    @Test
    void differentTextsAreEmbeddedSeparately() {
        when(delegate.embed("환불 돼요?")).thenReturn(new float[]{0.3f});
        when(delegate.embed("배송 얼마나 걸려요?")).thenReturn(new float[]{0.4f});

        cachingEmbeddingModel.embed("환불 돼요?");
        cachingEmbeddingModel.embed("배송 얼마나 걸려요?");

        verify(delegate, times(1)).embed("환불 돼요?");
        verify(delegate, times(1)).embed("배송 얼마나 걸려요?");
    }

    @Test
    void cachedVectorIsNotMutatedByCaller() {
        when(delegate.embed("질문")).thenReturn(new float[]{0.5f});

        float[] first = cachingEmbeddingModel.embed("질문");
        first[0] = 9.9f;

        assertThat(cachingEmbeddingModel.embed("질문")).containsExactly(0.5f);
    }

    @Test
    void documentBatchEmbeddingIsDelegatedWithoutCache() {
        List<Document> documents = List.of(new Document("리뷰 본문"));
        when(delegate.embed(anyList(), any(), any())).thenReturn(List.of(new float[]{0.7f}));

        cachingEmbeddingModel.embed(documents, null, null);
        cachingEmbeddingModel.embed(documents, null, null);

        verify(delegate, times(2)).embed(documents, (EmbeddingOptions) null, (BatchingStrategy) null);
    }
}
