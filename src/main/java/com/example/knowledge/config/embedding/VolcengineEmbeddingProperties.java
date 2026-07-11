package com.example.knowledge.config.embedding;

/**
 * 火山引擎 Embedding 配置（doubao-embedding-vision-251215 multimodal API）。
 */
public class VolcengineEmbeddingProperties {

    private String apiKey;
    private String baseUrl = "https://ark.cn-beijing.volces.com";
    private String model = "doubao-embedding-vision-251215";
    private Integer dimension = 2048;

    public String getApiKey() { return apiKey; }
    public void setApiKey(String apiKey) { this.apiKey = apiKey; }

    public String getBaseUrl() { return baseUrl; }
    public void setBaseUrl(String baseUrl) { this.baseUrl = baseUrl; }

    public String getModel() { return model; }
    public void setModel(String model) { this.model = model; }

    public Integer getDimension() { return dimension; }
    public void setDimension(Integer dimension) { this.dimension = dimension; }
}
