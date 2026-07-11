package com.example.knowledge.service.retrieval;

import com.example.knowledge.dto.RetrievedChunk;
import com.example.knowledge.service.VectorSearchService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 混合检索编排服务。
 * <p>
 * 串起完整检索流水线：
 *   向量检索 + 关键词检索 → RRF 融合 → 上下文压缩 → 编号
 * <p>
 * 由 ChatOrchestrator 调用，替代直接调 VectorSearchService。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class HybridSearchService {

    private final VectorSearchService vectorSearchService;
    private final KeywordSearchService keywordSearchService;
    private final RrfFusionService rrfFusionService;
    private final ContextCompressionService contextCompressionService;
    private final ObjectProvider<RerankService> rerankServiceProvider;

    @Value("${rag.retrieval.rerank.enabled:false}")
    private boolean rerankEnabled;

    @Value("${rag.retrieval.top-k-vector:20}")
    private int topKVector;

    @Value("${rag.retrieval.top-k-final:5}")
    private int topKFinal;

    @Value("${rag.retrieval.compression-enabled:true}")
    private boolean compressionEnabled;

    /**
     * 执行混合检索。
     *
     * @param query    用户问题（已脱敏）
     * @param tenantId 租户 ID
     * @return 融合 + 压缩后的 chunk 列表（已编号，用于答案引用）
     */
    public List<RetrievedChunk> search(String query, String tenantId) {
        long start = System.currentTimeMillis();

        // 1. 双路召回
        List<RetrievedChunk> vectorResults = vectorSearchService.search(query, tenantId, topKVector);
        List<RetrievedChunk> keywordResults = keywordSearchService.search(query, tenantId);

        log.debug("混合检索召回: vector={}, keyword={}", vectorResults.size(), keywordResults.size());

        // 2. RRF 融合（取 topKFinal * 2 作为压缩前的候选池）
        List<RetrievedChunk> fused = rrfFusionService.fuse(vectorResults, keywordResults, topKFinal * 2);

        // 2.5 Rerank 精排（可选）
        if (rerankEnabled) {
            RerankService reranker = rerankServiceProvider.getIfAvailable();
            if (reranker != null) {
                fused = reranker.rerank(query, fused, topKFinal * 2);
            }
        }

        // 3. 上下文压缩
        List<RetrievedChunk> result = compressionEnabled
                ? contextCompressionService.compress(fused)
                : fused;

        // 4. 取最终 topK
        if (result.size() > topKFinal) {
            result = result.subList(0, topKFinal);
        }

        // 5. 编号（用于答案引用 [1] [2] ...）
        for (int i = 0; i < result.size(); i++) {
            result.get(i).setChunkIndex(i + 1);
        }

        log.info("混合检索完成: query='{}', fused={}, final={}, latency={}ms",
                query, fused.size(), result.size(), System.currentTimeMillis() - start);
        return result;
    }
}