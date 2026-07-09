package com.example.knowledge.service;

import com.example.knowledge.config.RagChunkingProperties;
import com.example.knowledge.entity.Chunk;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentChunkService {

    private final RagChunkingProperties chunkingProperties;

    public List<Chunk> split(String documentId, String tenantId, String text) {
        int chunkSize = chunkingProperties.getChunkSize();
        int chunkOverlap = chunkingProperties.getChunkOverlap();
        String[] sepArray = chunkingProperties.getSeparators().toArray(new String[0]);

        List<Chunk> chunks = new ArrayList<>();
        int start = 0;
        int chunkIndex = 0;

        text = preClean(text);

        while (start < text.length()) {
            int end = Math.min(start + chunkSize, text.length());

            if (end < text.length()) {
                int bestSplit = findBestSplitPoint(text, start, end, sepArray, chunkSize);
                if (bestSplit > start) {
                    end = bestSplit;
                }
            }

            String chunkContent = text.substring(start, end).trim();
            if (StringUtils.hasText(chunkContent)) {
                Chunk chunk = new Chunk();
                chunk.setId(UUID.randomUUID().toString());
                chunk.setTenantId(tenantId);
                chunk.setDocumentId(documentId);
                chunk.setChunkIndex(chunkIndex++);
                chunk.setContent(chunkContent);
                chunk.setStartOffset(start);
                chunk.setEndOffset(end);
                chunk.setTokenCount(estimateTokens(chunkContent));
                chunk.setCreatedAt(LocalDateTime.now());
                chunks.add(chunk);
            }

            start = end - chunkOverlap;
            if (start < 0) start = 0;
            // 当 end 已到达文本末尾，直接跳出，防止死循环
            if (end >= text.length()) break;
        }

        log.info("文档切分完成: docId={}, chunks={}", documentId, chunks.size());
        return chunks;
    }

    private int findBestSplitPoint(String text, int start, int end, String[] sepArray, int chunkSize) {
        for (String sep : sepArray) {
            int pos = text.lastIndexOf(sep, end);
            if (pos > start && pos > end - chunkSize / 2) {
                return pos + sep.length();
            }
        }
        return end;
    }

    private String preClean(String text) {
        text = text.replaceAll("\\s+", " ");
        text = text.replaceAll("[\\x00-\\x1F\\x7F]", "");
        text = text.replaceAll("\\r\\n?", "\n");
        return text.trim();
    }

    private static final java.util.regex.Pattern WHITESPACE = java.util.regex.Pattern.compile("\\s+");

    private int estimateTokens(String text) {
        int chineseChars = 0;
        for (char c : text.toCharArray()) {
            if (Character.UnicodeBlock.of(c) == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS) {
                chineseChars++;
            }
        }
        // 使用预编译的 Pattern 避免每次调用都编译正则
        int englishWords = WHITESPACE.split(text).length;
        return chineseChars + (int) (englishWords * 1.3);
    }
}
