package com.liquordb.ai.config;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.BatchingStrategy;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingOptions;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;

import java.time.Duration;
import java.util.List;

/**
 * 단일 텍스트 임베딩(embed(String)) 결과를 짧게 캐시하는 EmbeddingModel 데코레이터.
 * <p>
 * VectorStore.similaritySearch()는 호출마다 질문을 다시 임베딩하므로,
 * 한 챗봇 요청에서 리뷰/정책 문서 검색을 연달아 하면 같은 질문이 두 번 임베딩된다.
 * 질문 검색 경로(embed(String))만 캐시하고, 인덱싱 경로(문서 배치 임베딩)는 그대로 위임한다.
 */
public class CachingEmbeddingModel implements EmbeddingModel {

    private final EmbeddingModel delegate;
    private final Cache<String, float[]> cache;

    public CachingEmbeddingModel(EmbeddingModel delegate, long maximumSize, Duration expireAfterWrite) {
        this.delegate = delegate;
        this.cache = Caffeine.newBuilder()
                .maximumSize(maximumSize)
                .expireAfterWrite(expireAfterWrite)
                .build();
    }

    @Override
    public float[] embed(String text) {
        if (text == null) {
            return delegate.embed(text);
        }
        float[] embedding = cache.get(text, delegate::embed);
        return embedding.clone();
    }

    @Override
    public EmbeddingResponse call(EmbeddingRequest request) {
        return delegate.call(request);
    }

    @Override
    public float[] embed(Document document) {
        return delegate.embed(document);
    }

    @Override
    public List<float[]> embed(List<Document> documents, EmbeddingOptions options, BatchingStrategy batchingStrategy) {
        return delegate.embed(documents, options, batchingStrategy);
    }

    @Override
    public int dimensions() {
        return delegate.dimensions();
    }
}
