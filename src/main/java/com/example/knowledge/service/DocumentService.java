package com.example.knowledge.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.knowledge.dto.DocumentVO;
import com.example.knowledge.entity.Document;
import com.example.knowledge.entity.DocumentStatus;
import com.example.knowledge.exception.BusinessException;
import com.example.knowledge.mapper.DocumentMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 文档管理服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentService {

    private final DocumentMapper documentMapper;
    private final StorageService storageService;
    private final DocumentProcessWorker processWorker;

    /**
     * 分页查询文档列表（按租户）
     *
     * @param tenantId 租户ID
     * @param page     页码（从1开始）
     * @param size     每页大小
     * @return 分页结果
     */
    public Page<DocumentVO> listDocuments(String tenantId, int page, int size) {
        Page<Document> pageParam = new Page<>(page, size);
        LambdaQueryWrapper<Document> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Document::getTenantId, tenantId);
        wrapper.orderByDesc(Document::getCreatedAt);

        Page<Document> documentPage = documentMapper.selectPage(pageParam, wrapper);

        List<DocumentVO> records = documentPage.getRecords().stream()
                .map(this::toVO)
                .toList();

        Page<DocumentVO> result = new Page<>(documentPage.getCurrent(), documentPage.getSize(), documentPage.getTotal());
        result.setRecords(records);
        return result;
    }

    /**
     * 获取文档详情
     *
     * @param tenantId 租户ID
     * @param id       文档ID
     * @return 文档详情
     */
    public DocumentVO getDocument(String tenantId, Long id) {
        Document doc = documentMapper.selectById(id);
        if (doc == null || !doc.getTenantId().equals(tenantId)) {
            throw new BusinessException("文档不存在");
        }
        return toVO(doc);
    }

    /**
     * 获取原始文档实体（供下载等内部使用）
     *
     * @param tenantId 租户ID
     * @param id       文档ID
     * @return 文档实体
     */
    public Document getDocumentEntity(String tenantId, Long id) {
        Document doc = documentMapper.selectById(id);
        if (doc == null || !doc.getTenantId().equals(tenantId)) {
            throw new BusinessException("文档不存在");
        }
        return doc;
    }

    /**
     * 读取文件内容（二进制）
     *
     * @param tenantId 租户ID
     * @param id       文档ID
     * @return 文件字节数组
     */
    public byte[] downloadDocument(String tenantId, Long id) {
        Document doc = getDocumentEntity(tenantId, id);
        return storageService.read(doc.getStoragePath());
    }

    /**
     * 删除文档（逻辑删除）
     *
     * @param tenantId 租户ID
     * @param id       文档ID
     */
    @Transactional
    public void deleteDocument(String tenantId, Long id) {
        Document doc = getDocumentEntity(tenantId, id);
        // 逻辑删除（MyBatis-Plus 自动处理）
        documentMapper.deleteById(id);
        // 物理删除存储文件
        storageService.delete(doc.getStoragePath());
        log.info("文档已删除: id={}, tenant={}", id, tenantId);
    }

    /**
     * 重试文档处理
     * <p>仅 PROCESSING（超时卡住）或 FAILED 状态可重试</p>
     *
     * @param tenantId 租户ID
     * @param id       文档ID
     * @return 文档视图对象
     */
    @Transactional
    public DocumentVO retryDocument(String tenantId, Long id) {
        Document doc = getDocumentEntity(tenantId, id);

        String currentStatus = doc.getStatus();
        if (!DocumentStatus.PROCESSING.name().equals(currentStatus)
                && !DocumentStatus.FAILED.name().equals(currentStatus)) {
            throw new BusinessException("仅处理中或失败的文档可重试，当前状态: " + currentStatus);
        }

        // 重置为 PROCESSING 状态，清空错误信息
        doc.setStatus(DocumentStatus.PROCESSING.name());
        doc.setErrorMessage(null);
        documentMapper.updateById(doc);

        log.info("文档重试处理: id={}, tenant={}, 原状态={}", id, tenantId, currentStatus);

        // 重新提交异步处理任务
        processWorker.submit(id);

        return toVO(doc);
    }

    private DocumentVO toVO(Document doc) {
        return DocumentVO.builder()
                .id(doc.getId())
                .title(doc.getTitle())
                .fileType(doc.getFileType())
                .fileSize(doc.getFileSize())
                .status(doc.getStatus())
                .statusLabel(DocumentStatus.getLabel(doc.getStatus()))
                .chunkCount(doc.getChunkCount())
                .createdAt(doc.getCreatedAt())
                .build();
    }
}
