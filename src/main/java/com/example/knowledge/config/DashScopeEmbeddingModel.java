package com.example.knowledge.config;

import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.http.MediaType;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 火山引擎 doubao-embedding-vision-251215 的 Spring AI 2.0 EmbeddingModel 适配器。
 * <p>
 * 调用火山引擎 multimodal embedding API：
 * POST https://ark.cn-beijing.volces.com/api/v3/embeddings/multimodal
 * <p>
 * 注意：multimodal API 每次调用将所有 input 融合为一个向量，
 * 因此每个 chunk 需独立调用一次 API。
 */
public class DashScopeEmbeddingModel implements EmbeddingModel {

    private final RestClient restClient;
    private final DashScopeEmbeddingProperties properties;

    public DashScopeEmbeddingModel(RestClient.Builder restClientBuilder,
                                   DashScopeEmbeddingProperties properties) {
        this.properties = properties;
        this.restClient = restClientBuilder
                .baseUrl(properties.getBaseUrl())
                .defaultHeader("Authorization", "Bearer " + properties.getApiKey())
                .build();
    }

    @Override
    public EmbeddingResponse call(EmbeddingRequest request) {
        List<String> texts = request.getInstructions();
        if (texts == null || texts.isEmpty()) {
            return new EmbeddingResponse(List.of());
        }

        String model = properties.getOptions().getModel();

        List<Embedding> embeddings = new ArrayList<>();
        for (int i = 0; i < texts.size(); i++) {
            Map<String, Object> body = Map.of(
                    "model", model,
                    "encoding_format", "float",
                    "input", List.of(
                            Map.of("type", "text", "text", texts.get(i))
                    )
            );

            VolcengineEmbeddingResponse response = restClient.post()
                    .uri("/api/v3/embeddings/multimodal")
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(VolcengineEmbeddingResponse.class);

            if (response == null || response.data() == null || response.data().embedding() == null) {
                throw new IllegalStateException("火山引擎 Embedding 响应为空: textIndex=" + i);
            }

            embeddings.add(new Embedding(toFloatArray(response.data().embedding()), i));
        }

        return new EmbeddingResponse(embeddings);
    }

    @Override
    public float[] embed(Document document) {
        return embed(getEmbeddingContent(document));
    }

    @Override
    public int dimensions() {
        Integer dimensions = properties.getOptions().getDimensions();
        return dimensions == null ? 1024 : dimensions;
    }

    @Override
    public String getEmbeddingContent(Document document) {
        String text = document.getText();
        if (StringUtils.hasText(text)) {
            return text;
        }
        return document.toString();
    }

    private float[] toFloatArray(List<Double> values) {
        float[] result = new float[values.size()];
        for (int i = 0; i < values.size(); i++) {
            result[i] = values.get(i).floatValue();
        }
        return result;
    }

    /**
     * 火山引擎 multimodal embedding 响应结构：
     * <pre>
     * {
     *   "data": {
     *     "embedding": [-0.123, ...],
     *     "object": "embedding"
     *   },
     *   "model": "doubao-embedding-vision-251215"
     * }
     * </pre>
     */
    record VolcengineEmbeddingResponse(VolcengineEmbeddingData data, String model) {}
    record VolcengineEmbeddingData(List<Double> embedding, String object) {}
}
