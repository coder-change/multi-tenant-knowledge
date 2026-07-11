package com.example.knowledge.config.embedding;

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
 * 火山引擎 doubao-embedding-vision-251215 的 EmbeddingModel 实现。
 * <p>
 * multimodal API 每次调用将所有 input 融合为一个向量，
 * 因此每个 chunk 独立调用一次 API。
 */
public class VolcengineEmbeddingModel implements EmbeddingModel {

    private final RestClient restClient;
    private final VolcengineEmbeddingProperties properties;

    public VolcengineEmbeddingModel(RestClient.Builder restClientBuilder,
                                    VolcengineEmbeddingProperties properties) {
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

        String model = properties.getModel();
        List<Embedding> embeddings = new ArrayList<>();
        for (int i = 0; i < texts.size(); i++) {
            Map<String, Object> body = Map.of(
                    "model", model,
                    "encoding_format", "float",
                    "input", List.of(Map.of("type", "text", "text", texts.get(i)))
            );

            VolcengineResponse response = restClient.post()
                    .uri("/api/v3/embeddings/multimodal")
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(VolcengineResponse.class);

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
        Integer dim = properties.getDimension();
        return dim == null ? 2048 : dim;
    }

    @Override
    public String getEmbeddingContent(Document document) {
        String text = document.getText();
        return StringUtils.hasText(text) ? text : document.toString();
    }

    private float[] toFloatArray(List<Double> values) {
        float[] result = new float[values.size()];
        for (int i = 0; i < values.size(); i++) {
            result[i] = values.get(i).floatValue();
        }
        return result;
    }

    record VolcengineResponse(VolcengineData data, String model) {}
    record VolcengineData(List<Double> embedding, String object) {}
}
