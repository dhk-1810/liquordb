package com.liquordb.ai.config;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.google.genai.text.GoogleGenAiTextEmbeddingModel;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import java.time.Duration;

@Configuration
public class EmbeddingCacheConfig {

    // 벡터 1건 ≈ 12KB(3072차원 float) → 최대 약 2.6MB
    private static final long CACHE_MAXIMUM_SIZE = 200;
    private static final Duration CACHE_EXPIRE_AFTER_WRITE = Duration.ofMinutes(1);

    @Bean
    @Primary
    public EmbeddingModel cachingEmbeddingModel(GoogleGenAiTextEmbeddingModel googleGenAiTextEmbeddingModel) {
        return new CachingEmbeddingModel(googleGenAiTextEmbeddingModel, CACHE_MAXIMUM_SIZE, CACHE_EXPIRE_AFTER_WRITE);
    }
}
