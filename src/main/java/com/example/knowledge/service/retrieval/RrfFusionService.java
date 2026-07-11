package com.example.knowledge.service.retrieval;

import com.example.knowledge.dto.RetrievedChunk;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * RRF（Reciprocal Rank Fusion）融合排序服务。
 * <p>
 * 将多路检索结果按排名倒数加权融合，公式：
 *   RRF(d) = Σ 1 / (k + rank_i(d))
 * 其中 k 通常取 60，rank_i(d) 是文档 d 在第 i 路检索中的排名（从 1 开始）。
 * <p>
 * 优势：不依赖各路 score 的绝对值（向量 cosine 与关键词命中数不可直接比较），
 * 只用排名，天然适合异构检索源融合。
 */
@Slf4j
@Service
public class RrfFusionService {

    private static final int K = 60;

    /**
     * 融合多路检索结果。
     *
     * @param vectorResults   向量检索结果（已按 score 降序）
     * @param keywordResults  关键词检索结果（已按 score 降序）
     * @param topK            最终保留数量
     * @return 融合后按 RRF 分数降序的列表，rrfScore 字段已填充
     */
    public List<RetrievedChunk> fuse(List<RetrievedChunk> vectorResults,
                                      List<RetrievedChunk> keywordResults,
                                      int topK) {
        Map<String, RetrievedChunk> merged = new HashMap<>();
        Map<String, Float> rrfScores = new HashMap<>();

        // 向量路
        rankAndAccumulate(vectorResults, merged, rrfScores);
        // 关键词路
        rankAndAccumulate(keywordResults, merged, rrfScores);

        // 按 RRF 分数降序
        List<RetrievedChunk> result = new ArrayList<>(merged.values());
        for (RetrievedChunk c : result) {
            c.setRrfScore(rrfScores.getOrDefault(c.getChunkId(), 0f));
        }
        result.sort((a, b) -> Float.compare(b.getRrfScore(), a.getRrfScore()));

        // 取 topK
        if (result.size() > topK) {
            result = result.subList(0, topK);
        }

        log.debug("RRF 融合: vector={}, keyword={}, fused={}, topK={}",
                vectorResults.size(), keywordResults.size(), result.size(), topK);
        return result;
    }

    private void rankAndAccumulate(List<RetrievedChunk> results,
                                    Map<String, RetrievedChunk> merged,
                                    Map<String, Float> rrfScores) {
        if (results == null) return;
        for (int i = 0; i < results.size(); i++) {
            RetrievedChunk c = results.get(i);
            String id = c.getChunkId();
            if (id == null) continue;

            // 累加 RRF 分数
            float contribution = 1.0f / (K + i + 1);
            rrfScores.merge(id, contribution, Float::sum);

            // 合并元信息（向量路与关键词路内容一致，保留首次出现的）
            merged.putIfAbsent(id, c);
        }
    }
}