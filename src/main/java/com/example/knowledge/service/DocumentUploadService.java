package com.example.knowledge.service;

import com.example.knowledge.config.RagDocumentProperties;
import com.example.knowledge.dto.DocumentVO;
import com.example.knowledge.dto.UploadRequest;
import com.example.knowledge.entity.Document;
import com.example.knowledge.entity.DocumentStatus;
import com.example.knowledge.exception.BusinessException;
import com.example.knowledge.mapper.DocumentMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.codec.digest.DigestUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Objects;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentUploadService {

    private final DocumentMapper documentMapper;
    private final StorageService storageService;
    private final DocumentProcessWorker processWorker;
    private final QuotaService quotaService;
    private final UsageLogService usageLogService;
    private final RagDocumentProperties documentProperties;

    /**
     * 自身代理（@Lazy 避免循环依赖）
     * 供 Facade 跨方法调用，确保 @Transactional 走 Spring 代理生效
     */
    @Autowired
    @Lazy
    private DocumentUploadService self;

    /**
     * 事务方法：仅做入库 + 用量记录
     * <p>不再在此方法内触发异步处理，避免事务未提交时异步线程读不到快照</p>
     */
    @Transactional
    public DocumentVO upload(UploadRequest request) {
        MultipartFile file = request.getFile();
        validateFile(file);

        String contentHash = computeHash(file);
        String tenantId = request.getTenantId();

        Optional<Document> existing = documentMapper.findByTenantIdAndContentHash(tenantId, contentHash);
        if (existing.isPresent()) {
            log.info("文件已存在，跳过上传: hash={}", contentHash);
            return toVO(existing.get());
        }

        // 配额校验：文档数 + 存储空间
        quotaService.checkDocumentQuota(tenantId);
        quotaService.checkStorageQuota(tenantId, file.getSize());

        String storagePath = storageService.store(file, tenantId);

        Document document = new Document();
        document.setTenantId(tenantId);
        document.setTitle(StringUtils.cleanPath(Objects.requireNonNull(file.getOriginalFilename())));
        document.setFileType(getFileExtension(file.getOriginalFilename()));
        document.setFileSize(file.getSize());
        document.setContentHash(contentHash);
        document.setStoragePath(storagePath);
        document.setDepartmentId(request.getDepartmentId());
        document.setUploaderId(request.getUploaderId());
        document.setUploaderName(request.getUploaderName());
        document.setTags(request.getTags() != null ? String.join(",", request.getTags()) : "");
        document.setStatus(DocumentStatus.UPLOADED.name());

        documentMapper.insert(document);
        log.info("文档已上传: id={}, tenant={}, title={}", document.getId(), tenantId, document.getTitle());

        // 记录用量（供配额统计与计费）
        usageLogService.recordUpload(tenantId, request.getUploaderId());

        return toVO(document);
    }

    /**
     * 供 Facade 调用：执行事务方法 + 事务提交后触发异步处理
     * <p>必须在事务边界之外调用 submit，否则异步线程会读到事务提交前的快照</p>
     */
    public DocumentVO uploadAndSubmit(UploadRequest request) {
        DocumentVO vo = self.upload(request);          // 走代理，事务生效；方法返回即 commit
        processWorker.submit(vo.getId());              // commit 后再提交异步任务
        return vo;
    }

    private void validateFile(MultipartFile file) {
        if (file.isEmpty()) {
            throw new BusinessException("文件不能为空");
        }

        long maxSize = documentProperties.getMaxSizeMb() * 1024L * 1024L;
        if (file.getSize() > maxSize) {
            throw new BusinessException("文件大小超过限制: " + documentProperties.getMaxSizeMb() + "MB");
        }

        String ext = getFileExtension(file.getOriginalFilename()).toLowerCase();
        if (!documentProperties.getAllowedTypes().contains(ext)) {
            throw new BusinessException("不支持的文件类型: " + ext);
        }
    }

    private String computeHash(MultipartFile file) {
        try {
            return DigestUtils.sha256Hex(file.getInputStream());
        } catch (IOException e) {
            throw new BusinessException("文件哈希计算失败", e);
        }
    }

    private String getFileExtension(String filename) {
        if (filename == null || !filename.contains(".")) {
            return "";
        }
        return filename.substring(filename.lastIndexOf(".") + 1);
    }

    private DocumentVO toVO(Document doc) {
        return DocumentVO.builder()
                .id(doc.getId())
                .title(doc.getTitle())
                .fileType(doc.getFileType())
                .fileSize(doc.getFileSize())
                .status(doc.getStatus())
                .chunkCount(doc.getChunkCount())
                .createdAt(doc.getCreatedAt())
                .build();
    }
}
