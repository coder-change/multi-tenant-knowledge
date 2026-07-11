package com.example.knowledge.config.embedding;

/**
 * OpenAI 兼容协议 Embedding 配置（千问 compatible-mode、DeepSeek 等通用）。
 */
public class OpenAiCompatibleEmbeddingProperties {

    private String apiKey;
    private String baseUrl;
    private String model;
    private Integer dimension = 1024;

    public String getApiKey() { return apiKey; }
    public void setApiKey(String apiKey) { this.apiKey = apiKey; }

    public String getBaseUrl() { return baseUrl; }
    public void setBaseUrl(String baseUrl) { this.baseUrl = baseUrl; }

    public String getModel() { return model; }
    public void setModel(String model) { this.model = model; }

    public Integer getDimension() { return dimension; }
    public void setDimension(Integer dimension) { this.dimension = dimension; }
}
