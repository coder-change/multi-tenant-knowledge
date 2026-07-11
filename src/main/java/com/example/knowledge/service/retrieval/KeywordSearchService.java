package com.example.knowledge.service.retrieval;

import com.example.knowledge.dto.RetrievedChunk;
import com.example.knowledge.entity.Chunk;
import com.example.knowledge.mapper.ChunkMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 关键词检索服务（基于 MySQL LIKE）。
 * <p>
 * 对用户问题做分词（简单空格/标点切分），在 document_chunks.content 上做模糊匹配。
 * 作为向量检索的补充，覆盖精确关键词命中场景。
 * 未来可替换为 Elasticsearch / OpenSearch。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KeywordSearchService {

    private final ChunkMapper chunkMapper;

    @Value("${rag.retrieval.top-k-keyword:20}")
    private int topKKeyword;

    /**
     * 关键词检索。
     *
     * @param query    用户问题
     * @param tenantId 租户 ID
     * @return 命中的 chunk 列表（score 用排名倒数近似）
     */
    public List<RetrievedChunk> search(String query, String tenantId) {
        List<String> keywords = tokenize(query);
        if (keywords.isEmpty()) {
            return List.of();
        }

        List<Chunk> chunks = chunkMapper.searchByKeywords(tenantId, keywords, topKKeyword);
        log.debug("关键词检索: query='{}', keywords={}, hits={}", query, keywords, chunks.size());

        List<RetrievedChunk> results = new ArrayList<>();
        for (int i = 0; i < chunks.size(); i++) {
            Chunk c = chunks.get(i);
            // score 用排名倒数归一化
            float score = 1.0f / (i + 1);
            results.add(RetrievedChunk.builder()
                    .chunkId(c.getId())
                    .documentId(c.getDocumentId())
                    .content(c.getContent())
                    .score(score)
                    .chunkIndex(c.getChunkIndex() != null ? c.getChunkIndex() : 0)
                    .sourceType("keyword")
                    .build());
        }
        return results;
    }

    /**
     * 简单分词：按空格和中英文标点切分，过滤过短词。
     */
    private List<String> tokenize(String query) {
        if (query == null || query.isBlank()) {
            return List.of();
        }
        String[] parts = query.split("[\\s,，。？?！!；;、]+");
        List<String> keywords = new ArrayList<>();
        for (String p : parts) {
            String trimmed = p.trim();
            if (trimmed.length() >= 2) {
                keywords.add(trimmed);
            }
        }
        return keywords;
    }
}