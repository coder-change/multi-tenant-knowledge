package com.example.knowledge.service;

import com.example.knowledge.dto.DocumentVO;
import com.example.knowledge.dto.UploadRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 文档上传对外门面（Facade）
 * <p>职责：在事务提交后再触发异步处理，解决「异步线程读到事务未提交快照」的问题</p>
 *
 * <p>调用链：Controller → Facade.uploadAndProcess → DocumentUploadService.upload（事务）→ 提交 → Facade.submit</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DocumentUploadFacade {

    private final DocumentUploadService uploadService;

    /**
     * 上传文档并在事务提交后触发异步处理
     *
     * @param request 上传请求
     * @return 文档视图对象
     */
    public DocumentVO uploadAndProcess(UploadRequest request) {
        // uploadService.uploadAndSubmit 内部走 self.upload() 走代理，保证事务生效；
        // upload() 方法返回即代表事务已 commit；之后才执行 processWorker.submit
        return uploadService.uploadAndSubmit(request);
    }
}