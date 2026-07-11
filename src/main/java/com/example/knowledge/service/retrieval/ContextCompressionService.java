package com.example.knowledge.service.retrieval;

import com.example.knowledge.dto.RetrievedChunk;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 上下文压缩服务。
 * <p>
 * 按 token 预算裁剪检索结果，避免 Prompt 超长导致截断或成本激增。
 * 策略：按 RRF 排序逐个加入，累计 token 超预算则停止（保持 chunk 语义完整，不做半截截断）。
 */
@Slf4j
@Service
public class ContextCompressionService {

    /** 上下文 token 预算（默认 2000，约 4000-6000 中文字符） */
    @Value("${rag.retrieval.context-token-budget:2000}")
    private int tokenBudget;

    /**
     * 压缩上下文，返回不超预算的 chunk 列表。
     *
     * @param chunks 已排序的候选 chunks
     * @return 裁剪后的列表
     */
    public List<RetrievedChunk> compress(List<RetrievedChunk> chunks) {
        if (chunks == null || chunks.isEmpty()) {
            return List.of();
        }

        List<RetrievedChunk> result = new ArrayList<>();
        int used = 0;

        for (RetrievedChunk c : chunks) {
            int tokens = estimateTokens(c.getContent());
            if (used + tokens > tokenBudget) {
                log.debug("上下文压缩：跳过 chunk（会超预算）used={}, chunk={}, budget={}",
                        used, tokens, tokenBudget);
                break;
            }
            result.add(c);
            used += tokens;
        }

        log.debug("上下文压缩：input={}, output={}, usedTokens={}, budget={}",
                chunks.size(), result.size(), used, tokenBudget);
        return result;
    }

    /**
     * 粗略 token 估算：中文约 1 字 = 1.5 token，英文按 4 字符 ≈ 1 token。
     */
    private int estimateTokens(String text) {
        if (text == null || text.isEmpty()) {
            return 0;
        }
        int cjk = 0;
        int other = 0;
        for (char ch : text.toCharArray()) {
            if (isCjk(ch)) {
                cjk++;
            } else {
                other++;
            }
        }
        return (int) (cjk * 1.5 + other / 4.0);
    }

    private boolean isCjk(char ch) {
        return (ch >= 0x4E00 && ch <= 0x9FFF)   // CJK 统一汉字
                || (ch >= 0x3400 && ch <= 0x4DBF) // CJK 扩展 A
                || (ch >= 0x3000 && ch <= 0x303F); // CJK 标点
    }
}