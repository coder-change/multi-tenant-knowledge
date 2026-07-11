package com.example.knowledge.service.retrieval;

import com.example.knowledge.dto.rerank.BgeRerankRequest;
import com.example.knowledge.dto.rerank.BgeRerankResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;

/**
 * BGE Cross-Encoder Reranker HTTP 客户端。
 * <p>
 * 兼容硅基流动、阿里云等标准 /rerank 接口。
 */
@Slf4j
@Component
public class BgeRerankerClient {

    private final RestClient restClient;

    @Value("${rag.retrieval.rerank.model:BAAI/bge-reranker-v2-m3}")
    private String model;

    @Value("${rag.retrieval.rerank.timeout-ms:5000}")
    private int timeoutMs;

    public BgeRerankerClient(
            @Value("${rag.retrieval.rerank.base-url:}") String baseUrl,
            @Value("${rag.retrieval.rerank.api-key:}") String apiKey) {
        if (baseUrl == null || baseUrl.isBlank()) {
            log.warn("Rerank base-url 未配置，Rerank 功能将不可用");
            this.restClient = null;
        } else {
            this.restClient = RestClient.builder()
                    .baseUrl(baseUrl)
                    .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                    .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                    .build();
        }
    }

    public BgeRerankResponse rerank(String query, List<String> documents, Integer topN) {
        if (restClient == null || documents == null || documents.isEmpty()) {
            return null;
        }
        BgeRerankRequest request = BgeRerankRequest.builder()
                .model(model)
                .query(query)
                .documents(documents)
                .top_n(topN)
                .return_documents(false)
                .build();

        try {
            return restClient.post()
                    .uri("/rerank")
                    .body(request)
                    .retrieve()
                    .body(BgeRerankResponse.class);
        } catch (Exception e) {
            log.error("Rerank 调用失败: {}", e.getMessage());
            return null;
        }
    }

    public boolean available() {
        return restClient != null;
    }
}
