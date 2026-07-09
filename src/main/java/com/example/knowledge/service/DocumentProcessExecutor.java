package com.example.knowledge.service;

import com.example.knowledge.entity.Chunk;
import com.example.knowledge.entity.Document;
import com.example.knowledge.entity.DocumentStatus;
import com.example.knowledge.exception.BusinessException;
import com.example.knowledge.mapper.DocumentMapper;
import com.example.knowledge.parser.DocumentParser;
import com.example.knowledge.parser.DocumentParserFactory;
import com.example.knowledge.dto.ParseResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 文档异步处理执行器
 * <p>从 DocumentProcessWorker 拆分，解决 @Async 自调用失效 + 事务可见性问题</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DocumentProcessExecutor {

    private final DocumentMapper documentMapper;
    private final StorageService storageService;
    private final DocumentParserFactory parserFactory;
    private final DocumentChunkService chunkService;
    private final DocumentIndexService indexService;

    /**
     * 异步处理文档（@Async 真正生效）
     *
     * @param documentId 文档ID
     */
    @Async("documentProcessorExecutor")
    public void process(Long documentId) {
        long startTime = System.currentTimeMillis();
        log.info("[文档处理] 开始: documentId={}", documentId);

        // 短暂等待，应对事务提交延迟（正常情况已提交，极端情况等 500ms）
        Document document = waitForDocument(documentId, 5, 100);
        if (document == null) {
            log.error("[文档处理] 文档不存在或等待超时: documentId={}", documentId);
            throw new BusinessException("文档不存在或处理超时: " + documentId);
        }

        log.info("[文档处理] 文档已加载: documentId={}, tenantId={}, title={}, fileType={}, fileSize={}",
                documentId, document.getTenantId(), document.getTitle(),
                document.getFileType(), document.getFileSize());

        try {
            // 阶段1：状态更新
            document.setStatus(DocumentStatus.PROCESSING.name());
            documentMapper.updateById(document);
            log.info("[文档处理] 状态更新为 PROCESSING: documentId={}", documentId);

            // 阶段2：读取文件
            long readStart = System.currentTimeMillis();
            byte[] content = storageService.read(document.getStoragePath());
            log.info("[文档处理] 文件读取完成: documentId={}, size={}bytes, 耗时={}ms",
                    documentId, content.length, System.currentTimeMillis() - readStart);

            // 阶段3：文档解析
            long parseStart = System.currentTimeMillis();
            DocumentParser parser = parserFactory.getParser(document.getFileType());
            log.info("[文档处理] 使用解析器: documentId={}, parser={}", documentId, parser.getClass().getSimpleName());
            ParseResult parseResult = parser.parse(content, document.getTitle());
            log.info("[文档处理] 文档解析完成: documentId={}, textLength={}, 耗时={}ms",
                    documentId, parseResult.getText().length(), System.currentTimeMillis() - parseStart);

            document.setParsedText(parseResult.getText());
            documentMapper.updateById(document);
            log.info("[文档处理] 解析文本已保存: documentId={}", documentId);
            
            System.out.println("Max Memory: " + Runtime.getRuntime().maxMemory() / 1024 / 1024 + "M");
            
            // 阶段4：智能切分
            long chunkStart = System.currentTimeMillis();
            List<Chunk> chunks = chunkService.split(
                    document.getId().toString(),
                    document.getTenantId(),
                    parseResult.getText()
            );
            log.info("[文档处理] 文档切分完成: documentId={}, chunkCount={}, 耗时={}ms",
                    documentId, chunks.size(), System.currentTimeMillis() - chunkStart);

            // 阶段5：向量化 + Milvus 入库
            long indexStart = System.currentTimeMillis();
            indexService.indexChunks(
                    document.getId().toString(),
                    document.getTenantId(),
                    chunks
            );
            log.info("[文档处理] 向量化+入库完成: documentId={}, chunkCount={}, 耗时={}ms",
                    documentId, chunks.size(), System.currentTimeMillis() - indexStart);

            // 阶段6：更新状态为完成
            document.setStatus(DocumentStatus.INDEXED.name());
            document.setChunkCount(chunks.size());
            document.setIndexedAt(LocalDateTime.now());
            documentMapper.updateById(document);

            long totalTime = System.currentTimeMillis() - startTime;
            log.info("[文档处理] 全部完成: documentId={}, chunks={}, 总耗时={}ms",
                    documentId, chunks.size(), totalTime);

        } catch (Exception e) {
            long totalTime = System.currentTimeMillis() - startTime;
            log.error("[文档处理] 处理失败: documentId={}, error={}, 总耗时={}ms",
                    documentId, e.getMessage(), totalTime, e);
            document.setStatus(DocumentStatus.FAILED.name());
            document.setErrorMessage(e.getMessage());
            documentMapper.updateById(document);
            log.info("[文档处理] 状态已更新为 FAILED: documentId={}", documentId);
        }
    }

    /**
     * 短暂重试等待文档可见
     * <p>改用 findRawById 绕过 MyBatis-Plus @TableLogic 插件，直接原生 SQL 查询</p>
     *
     * @param documentId 文档ID
     * @param retries    重试次数
     * @param delayMs    每次等待毫秒
     * @return 文档对象，未找到返回 null
     */
    private Document waitForDocument(Long documentId, int retries, long delayMs) {
        for (int i = 0; i < retries; i++) {
            // 改用原生 SQL 绕过 @TableLogic 过滤，排查是否 MP 插件导致查询失败
            Document doc = documentMapper.findRawById(documentId).orElse(null);
            if (doc != null) {
                log.info("文档已可见: id={} (第{}次尝试)", documentId, i + 1);
                return doc;
            }
            if (i < retries - 1) {
                log.warn("文档尚未可见，等待 {}ms 后重试: id={}", delayMs, documentId);
                try {
                    Thread.sleep(delayMs);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return null;
                }
            }
        }
        return documentMapper.findRawById(documentId).orElse(null);
    }
}
