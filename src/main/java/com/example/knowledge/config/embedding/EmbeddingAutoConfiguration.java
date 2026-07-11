package com.example.knowledge.config.embedding;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

/**
 * Embedding provider 自动配置。
 * <p>
 * 按 spring.ai.embedding.provider 选择性注册对应 EmbeddingModel Bean：
 *   volcengine       → VolcengineEmbeddingModel
 *   openai-compatible → OpenAiCompatibleEmbeddingModel
 *   ollama           → 由 spring-ai-starter-model-ollama 自动配置（本类不注册）
 * <p>
 * 三个 @Configuration 通过 provider 取值互斥，同一时刻仅一个生效。
 */
@Configuration
@EnableConfigurationProperties(EmbeddingProperties.class)
public class EmbeddingAutoConfiguration {

    @Configuration
    @ConditionalOnProperty(prefix = "spring.ai.embedding", name = "provider",
            havingValue = "volcengine", matchIfMissing = true)
    static class VolcengineConfig {
        @Bean
        @ConditionalOnMissingBean(EmbeddingModel.class)
        public EmbeddingModel volcengineEmbeddingModel(RestClient.Builder restClientBuilder,
                                                       EmbeddingProperties properties) {
            return new VolcengineEmbeddingModel(restClientBuilder, properties.getVolcengine());
        }
    }

    @Configuration
    @ConditionalOnProperty(prefix = "spring.ai.embedding", name = "provider",
            havingValue = "openai-compatible")
    static class OpenAiCompatibleConfig {
        @Bean
        @ConditionalOnMissingBean(EmbeddingModel.class)
        public EmbeddingModel openAiCompatibleEmbeddingModel(RestClient.Builder restClientBuilder,
                                                             EmbeddingProperties properties) {
            return new OpenAiCompatibleEmbeddingModel(restClientBuilder, properties.getOpenAiCompatible());
        }
    }
}
