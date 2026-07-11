package com.example.knowledge.service.retrieval;

import com.example.knowledge.dto.RetrievedChunk;
import com.example.knowledge.dto.rerank.BgeRerankResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "rag.retrieval.rerank", name = "enabled", havingValue = "true")
public class CrossEncoderRerankService implements RerankService {

    private final BgeRerankerClient rerankerClient;

    @Value("${rag.retrieval.rerank.top-k:10}")
    private int rerankTopK;

    @Override
    public List<RetrievedChunk> rerank(String query, List<RetrievedChunk> chunks, int topK) {
        if (!rerankerClient.available() || chunks == null || chunks.size() < 2) {
            return chunks;
        }

        List<String> documents = chunks.stream()
                .map(RetrievedChunk::getContent)
                .toList();

        BgeRerankResponse response = rerankerClient.rerank(query, documents, Math.min(rerankTopK, chunks.size()));
        if (response == null || response.getResults() == null) {
            log.warn("Rerank 返回为空，回退到原始排序");
            return chunks;
        }

        List<RetrievedChunk> reranked = new ArrayList<>();
        for (BgeRerankResponse.Result r : response.getResults()) {
            int idx = r.getIndex();
            if (idx >= 0 && idx < chunks.size()) {
                RetrievedChunk c = chunks.get(idx);
                c.setRerankScore(r.getRelevance_score() != null ? r.getRelevance_score().floatValue() : 0f);
                reranked.add(c);
            }
        }

        if (reranked.size() > topK) {
            reranked = reranked.subList(0, topK);
        }

        log.debug("Rerank 完成: input={}, output={}", chunks.size(), reranked.size());
        return reranked;
    }
}
