package com.example.knowledge.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 火山引擎 Embedding 配置（doubao-embedding-vision-251215）。
 * <p>
 * 配置前缀 spring.ai.volcengine.embedding，由项目内自定义 EmbeddingModel 直接调用火山引擎 REST API。
 */
@ConfigurationProperties(prefix = "spring.ai.volcengine.embedding")
public class DashScopeEmbeddingProperties {

    private String apiKey;

    private String baseUrl = "https://ark.cn-beijing.volces.com";

    private final Options options = new Options();

    public String getApiKey() {
        return apiKey;
    }

    public void setApiKey(String apiKey) {
        this.apiKey = apiKey;
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public Options getOptions() {
        return options;
    }

    public static class Options {
        private String model = "doubao-embedding-vision-251215";

        private Integer dimensions = 2048;

        public String getModel() {
            return model;
        }

        public void setModel(String model) {
            this.model = model;
        }

        public Integer getDimensions() {
            return dimensions;
        }

        public void setDimensions(Integer dimensions) {
            this.dimensions = dimensions;
        }
    }
}
