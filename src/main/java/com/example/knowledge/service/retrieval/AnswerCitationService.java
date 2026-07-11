package com.example.knowledge.service.retrieval;

import com.example.knowledge.dto.RetrievedChunk;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 答案引用对齐服务。
 * <p>
 * 检测 LLM 回答中的引用标记（如 [1] [2]），验证其是否对应有效 source，
 * 并在回答末尾补充来源索引（如果 LLM 未主动标注）。
 */
@Slf4j
@Service
public class AnswerCitationService {

    // 匹配 [1] [12] 这类引用标记
    private static final Pattern CITATION_PATTERN = Pattern.compile("\\[(\\d+)]");

    /**
     * 对齐答案引用。
     *
     * @param answer LLM 原始回答
     * @param chunks 检索到的 chunks（已编号）
     * @return 处理后的回答（含合法引用 + 来源索引）
     */
    public String alignCitations(String answer, List<RetrievedChunk> chunks) {
        if (answer == null || chunks == null || chunks.isEmpty()) {
            return answer;
        }

        // 1. 校验已有引用是否合法（编号不超过 chunks 数量）
        Matcher matcher = CITATION_PATTERN.matcher(answer);
        StringBuilder cleaned = new StringBuilder();
        int lastEnd = 0;
        while (matcher.find()) {
            cleaned.append(answer, lastEnd, matcher.start());
            int refNum = Integer.parseInt(matcher.group(1));
            if (refNum >= 1 && refNum <= chunks.size()) {
                cleaned.append(matcher.group());
            } else {
                log.debug("移除非法引用: [{}]", refNum);
            }
            lastEnd = matcher.end();
        }
        cleaned.append(answer, lastEnd, answer.length());
        String result = cleaned.toString();

        // 2. 如果回答中没有任何合法引用，追加来源索引
        if (!hasValidCitation(result, chunks.size())) {
            result = appendSourceIndex(result, chunks);
        }

        return result;
    }

    private boolean hasValidCitation(String text, int maxRef) {
        Matcher matcher = CITATION_PATTERN.matcher(text);
        while (matcher.find()) {
            int refNum = Integer.parseInt(matcher.group(1));
            if (refNum >= 1 && refNum <= maxRef) {
                return true;
            }
        }
        return false;
    }

    private String appendSourceIndex(String answer, List<RetrievedChunk> chunks) {
        StringBuilder sb = new StringBuilder(answer);
        sb.append("\n\n---\n**来源参考：**\n");
        for (RetrievedChunk c : chunks) {
            String docId = c.getDocumentId() != null ? c.getDocumentId() : "未知";
            String preview = truncate(c.getContent(), 50);
            sb.append(String.format("[%d] 文档 %s：%s\n",
                    c.getChunkIndex(), docId, preview));
        }
        return sb.toString();
    }

    private String truncate(String text, int max) {
        if (text == null) return "";
        String clean = text.replaceAll("\\s+", " ").trim();
        return clean.length() > max ? clean.substring(0, max) + "..." : clean;
    }
}