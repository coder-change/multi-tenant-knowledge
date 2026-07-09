package com.example.knowledge.config;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

/**
 * AI 模型配置。
 *
 * 架构：双模型提供商
 *   Chat      → DeepSeek（deepseek-v4-pro），OpenAI 兼容协议
 *                由 spring-ai-starter-model-openai 自动配置（spring.ai.openai.*）
 *                注册 Bean：openAiChatModel
 *   Embedding → 阿里通义 DashScope（text-embedding-v3，1024 维）
 *                由项目内 DashScopeEmbeddingModel 直接调用 REST API
 *
 * 之所以 Embedding 单独走 DashScope：DeepSeek 官方 API 不提供 embedding 接口。
 * 为避免 OpenAI starter 注册的 openAiEmbeddingModel 被误用（它会调 DeepSeek 的
 * /v1/embeddings 报错），在主类排除 OpenAiEmbeddingAutoConfiguration。
 *
 * Spring AI Alibaba 1.1.x 的 DashScope 自动配置依赖 Spring Boot 3 的类路径，
 * 与 Spring Boot 4 + Spring AI 2.0 不兼容，因此这里不使用该 starter 的自动配置。
 */
@Configuration
@EnableConfigurationProperties({DashScopeEmbeddingProperties.class, RagChunkingProperties.class, RagDocumentProperties.class})
public class AiConfig {

    @Bean
    @ConditionalOnMissingBean
    public ChatClient chatClient(@Qualifier("openAiChatModel") ChatModel chatModel) {
        return ChatClient.builder(chatModel).build();
    }

    @Bean
    @ConditionalOnMissingBean
    public EmbeddingModel embeddingModel(RestClient.Builder restClientBuilder,
                                         DashScopeEmbeddingProperties properties) {
        return new DashScopeEmbeddingModel(restClientBuilder, properties);
    }
}
