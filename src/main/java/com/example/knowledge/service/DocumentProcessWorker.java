package com.example.knowledge.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 文档处理入口（对外Facade）
 * <p>真正的异步处理逻辑已移至 {@link DocumentProcessExecutor}</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DocumentProcessWorker {

    private final DocumentProcessExecutor processExecutor;

    /**
     * 提交文档处理任务
     * <p>通过跨Bean调用，确保 @Async 代理生效</p>
     *
     * @param documentId 文档ID
     */
    public void submit(Long documentId) {
        log.info("提交文档处理任务: {}", documentId);
        // 跨Bean调用，走Spring代理，@Async真正生效
        processExecutor.process(documentId);
    }
}
