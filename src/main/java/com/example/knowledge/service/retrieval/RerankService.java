package com.example.knowledge.service.retrieval;

import com.example.knowledge.dto.RetrievedChunk;
import java.util.List;

/**
 * 重排序服务接口。
 * <p>
 * 对候选 chunks 按 query 相关性重新排序，提升 TopK 精度。
 */
public interface RerankService {

    /**
     * 对候选文档进行重排序。
     *
     * @param query  查询文本
     * @param chunks 候选 chunks（已按某种方式预排序）
     * @param topK   最终保留数量
     * @return 按 rerankScore 降序的列表
     */
    List<RetrievedChunk> rerank(String query, List<RetrievedChunk> chunks, int topK);
}
