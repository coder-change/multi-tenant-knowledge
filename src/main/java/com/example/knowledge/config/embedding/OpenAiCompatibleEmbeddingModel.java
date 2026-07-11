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
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * OpenAI 兼容协议 EmbeddingModel 实现（千问 compatible-mode、DeepSeek 等通用）。
 * <p>
 * 标准 /v1/embeddings 端点，一次请求传 N 个文本，返回 N 个向量。
 */
public class OpenAiCompatibleEmbeddingModel implements EmbeddingModel {

    private final RestClient restClient;
    private final OpenAiCompatibleEmbeddingProperties properties;

    public OpenAiCompatibleEmbeddingModel(RestClient.Builder restClientBuilder,
                                          OpenAiCompatibleEmbeddingProperties properties) {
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

        Map<String, Object> body = Map.of(
                "model", properties.getModel(),
                "input", texts
        );

        OpenAiResponse response = restClient.post()
                .uri("/v1/embeddings")
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(OpenAiResponse.class);

        if (response == null || response.data() == null) {
            throw new IllegalStateException("OpenAI 兼容 Embedding 响应为空");
        }

        // 响应按 index 排序后映射
        List<OpenAiEmbeddingItem> sorted = new ArrayList<>(response.data());
        sorted.sort(Comparator.comparingInt(OpenAiEmbeddingItem::index));

        List<Embedding> embeddings = new ArrayList<>();
        for (OpenAiEmbeddingItem item : sorted) {
            embeddings.add(new Embedding(toFloatArray(item.embedding()), item.index()));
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
        return dim == null ? 1024 : dim;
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

    record OpenAiResponse(List<OpenAiEmbeddingItem> data, String model) {}
    record OpenAiEmbeddingItem(List<Double> embedding, int index) {}
}
