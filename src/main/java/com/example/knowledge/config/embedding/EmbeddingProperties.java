package com.example.knowledge.config.embedding;

import jakarta.annotation.PostConstruct;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.Set;

/**
 * Embedding 统一配置入口。
 * <p>
 * 通过 provider 字段切换具体供应商：volcengine | openai-compatible
 * （ollama 走 spring-ai-starter-model-ollama 自动配置，单独处理）。
 */
@ConfigurationProperties(prefix = "spring.ai.embedding")
public class EmbeddingProperties {

    private static final Set<String> SUPPORTED = Set.of("volcengine", "openai-compatible", "ollama");

    /** 当前激活的 provider */
    private String provider = "volcengine";

    private final VolcengineEmbeddingProperties volcengine = new VolcengineEmbeddingProperties();
    private final OpenAiCompatibleEmbeddingProperties openAiCompatible = new OpenAiCompatibleEmbeddingProperties();

    @PostConstruct
    void validate() {
        if (!SUPPORTED.contains(provider)) {
            throw new IllegalStateException(
                    "不支持的 embedding provider: " + provider + "，可选: " + SUPPORTED);
        }
    }

    public String getProvider() { return provider; }
    public void setProvider(String provider) { this.provider = provider; }

    public VolcengineEmbeddingProperties getVolcengine() { return volcengine; }

    // YAML 中 key 是 open-ai-compatible，Spring Boot relaxed binding 自动映射到 openAiCompatible
    public OpenAiCompatibleEmbeddingProperties getOpenAiCompatible() { return openAiCompatible; }
}
