package com.example.knowledge.service;

import com.example.knowledge.entity.Chunk;
import com.example.knowledge.mapper.ChunkMapper;
import com.google.gson.JsonObject;
import io.milvus.v2.client.MilvusClientV2;
import io.milvus.v2.service.vector.request.InsertReq;
import io.milvus.v2.service.vector.response.InsertResp;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentIndexService {

    private final EmbeddingModel embeddingModel;
    private final ChunkMapper chunkMapper;
    private final MilvusClientV2 milvusClient;

    @Value("${spring.ai.vectorstore.milvus.collection.name:rag_chunks}")
    private String collectionName;

    @Transactional
    public void indexChunks(String documentId, String tenantId, List<Chunk> chunks) {
        if (chunks.isEmpty()) return;

        List<List<Float>> embeddings = embedChunks(chunks);
        List<String> vectorIds = storeInMilvus(tenantId, documentId, chunks, embeddings);

        for (int i = 0; i < chunks.size(); i++) {
            chunks.get(i).setVectorId(vectorIds.get(i));
            chunkMapper.insert(chunks.get(i));
        }

        log.info("Chunk 索引入库完成: docId={}, chunks={}", documentId, chunks.size());
    }

    private List<List<Float>> embedChunks(List<Chunk> chunks) {
        List<String> texts = chunks.stream()
                .map(Chunk::getContent)
                .collect(Collectors.toList());

        EmbeddingRequest request = new EmbeddingRequest(texts, null);
        EmbeddingResponse response = embeddingModel.call(request);

        List<List<Float>> embeddings = new ArrayList<>();
        for (int i = 0; i < response.getResults().size(); i++) {
            float[] arr = response.getResults().get(i).getOutput();
            List<Float> list = new ArrayList<>();
            for (float v : arr) {
                list.add(v);
            }
            embeddings.add(list);
        }
        return embeddings;
    }

    private List<String> storeInMilvus(String tenantId, String documentId,
                                       List<Chunk> chunks, List<List<Float>> embeddings) {
        List<String> vectorIds = new ArrayList<>();
        List<JsonObject> data = new ArrayList<>();

        for (int i = 0; i < chunks.size(); i++) {
            String vectorId = UUID.randomUUID().toString();
            vectorIds.add(vectorId);

            // 构造向量字段
            com.google.gson.JsonArray vectorArr = new com.google.gson.JsonArray();
            for (Float v : embeddings.get(i)) {
                vectorArr.add(v);
            }

            JsonObject row = new JsonObject();
            row.addProperty("id", vectorId);
            row.add("vector", vectorArr);
            row.addProperty("tenant_id", tenantId);
            row.addProperty("document_id", documentId);
            row.addProperty("content", chunks.get(i).getContent());
            data.add(row);
        }

        InsertReq insertReq = InsertReq.builder()
                .collectionName(collectionName)
                .data(data)
                .build();

        try {
            InsertResp resp = milvusClient.insert(insertReq);
            log.debug("Milvus 插入成功: insertCnt={}", resp.getInsertCnt());
        } catch (Exception e) {
            log.error("Milvus 插入失败", e);
            throw new RuntimeException("向量入库失败", e);
        }

        return vectorIds;
    }
}
