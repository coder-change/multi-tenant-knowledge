package com.example.knowledge.service;

import com.example.knowledge.dto.RetrievedChunk;
import io.milvus.v2.client.MilvusClientV2;
import io.milvus.v2.service.vector.request.SearchReq;
import io.milvus.v2.service.vector.request.data.FloatVec;
import io.milvus.v2.service.vector.response.SearchResp;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class VectorSearchService {

    private final EmbeddingModel embeddingModel;
    private final MilvusClientV2 milvusClient;

    @Value("${spring.ai.vectorstore.milvus.collection.name:rag_chunks}")
    private String collectionName;

    @Value("${rag.retrieval.top-k-vector:20}")
    private int topK;

    public List<RetrievedChunk> search(String query, String tenantId, int topKOverride) {
        float[] queryEmbedding = embedQuery(query);
        int limit = topKOverride > 0 ? topKOverride : topK;

        String expr = "tenant_id == \"" + tenantId + "\"";

        List<String> outputFields = List.of("id", "document_id", "content");

        SearchReq searchReq = SearchReq.builder()
                .collectionName(collectionName)
                .data(Collections.singletonList(new FloatVec(queryEmbedding)))
                .annsField("vector")
                .topK(limit)
                .outputFields(outputFields)
                .filter(expr)
                .build();

        try {
            SearchResp response = milvusClient.search(searchReq);
            return parseResults(response);
        } catch (Exception e) {
            log.error("Milvus 检索失败: {}", e.getMessage(), e);
            return Collections.emptyList();
        }
    }

    private float[] embedQuery(String query) {
        return embeddingModel.embed(query);
    }

    @SuppressWarnings("unchecked")
    private List<RetrievedChunk> parseResults(SearchResp response) {
        List<RetrievedChunk> results = new ArrayList<>();

        List<List<SearchResp.SearchResult>> groups = response.getSearchResults();
        if (groups == null || groups.isEmpty()) {
            return results;
        }

        for (List<SearchResp.SearchResult> group : groups) {
            for (SearchResp.SearchResult result : group) {
                Map<String, Object> entity = (Map<String, Object>) result.getEntity();
                Float score = result.getScore();
                RetrievedChunk chunk = RetrievedChunk.builder()
                        .chunkId(entity.get("id") != null ? entity.get("id").toString() : null)
                        .documentId(entity.get("document_id") != null ? entity.get("document_id").toString() : null)
                        .content(entity.get("content") != null ? entity.get("content").toString() : null)
                        .score(score != null ? score : 0f)
                        .sourceType("vector")
                        .build();
                results.add(chunk);
            }
        }

        return results;
    }
}
