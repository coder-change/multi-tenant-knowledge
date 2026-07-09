package com.example.knowledge.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.knowledge.aspect.Auditable;
import com.example.knowledge.dto.DocumentVO;
import com.example.knowledge.dto.UploadRequest;
import com.example.knowledge.service.DocumentService;
import com.example.knowledge.service.DocumentUploadFacade;
import com.example.knowledge.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/v1/documents")
@RequiredArgsConstructor
public class DocumentController {

    private final DocumentUploadFacade uploadFacade;
    private final DocumentService documentService;

    /**
     * 上传文档
     */
    @Auditable(action = "UPLOAD", resourceType = "DOCUMENT")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<DocumentVO> upload(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "departmentId", required = false) Long departmentId,
            @RequestParam(value = "tags", required = false) List<String> tags) {

        UploadRequest request = UploadRequest.builder()
                .file(file)
                .tenantId(TenantContext.getTenantId())
                .departmentId(departmentId)
                .uploaderId(TenantContext.getUserId())
                .tags(tags)
                .build();

        return ResponseEntity.ok(uploadFacade.uploadAndProcess(request));
    }

    /**
     * 批量上传
     */
    @Auditable(action = "UPLOAD_BATCH", resourceType = "DOCUMENT")
    @PostMapping(value = "/batch", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<List<DocumentVO>> uploadBatch(
            @RequestParam("files") List<MultipartFile> files) {

        List<DocumentVO> documents = files.stream()
                .map(file -> UploadRequest.builder()
                        .file(file)
                        .tenantId(TenantContext.getTenantId())
                        .uploaderId(TenantContext.getUserId())
                        .build())
                .map(uploadFacade::uploadAndProcess)
                .toList();

        return ResponseEntity.ok(documents);
    }

    /**
     * 分页查询文档列表
     *
     * @param page 页码（从1开始，默认1）
     * @param size 每页大小（默认10）
     */
    @Auditable(action = "LIST", resourceType = "DOCUMENT")
    @GetMapping
    public ResponseEntity<Page<DocumentVO>> listDocuments(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        Page<DocumentVO> result = documentService.listDocuments(TenantContext.getTenantId(), page, size);
        return ResponseEntity.ok(result);
    }

    /**
     * 查看文档详情
     *
     * @param id 文档ID
     */
    @Auditable(action = "VIEW", resourceType = "DOCUMENT")
    @GetMapping("/{id}")
    public ResponseEntity<DocumentVO> getDocument(@PathVariable Long id) {
        DocumentVO vo = documentService.getDocument(TenantContext.getTenantId(), id);
        return ResponseEntity.ok(vo);
    }

    /**
     * 下载文档
     *
     * @param id 文档ID
     */
    @Auditable(action = "DOWNLOAD", resourceType = "DOCUMENT")
    @GetMapping("/{id}/download")
    public ResponseEntity<Resource> downloadDocument(@PathVariable Long id) {
        byte[] content = documentService.downloadDocument(TenantContext.getTenantId(), id);
        ByteArrayResource resource = new ByteArrayResource(content);

        DocumentVO vo = documentService.getDocument(TenantContext.getTenantId(), id);
        HttpHeaders headers = new HttpHeaders();
        headers.add(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + vo.getTitle() + "\"");
        headers.add(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_OCTET_STREAM_VALUE);

        return ResponseEntity.ok()
                .headers(headers)
                .contentLength(content.length)
                .body(resource);
    }

    /**
     * 删除文档（逻辑删除）
     *
     * @param id 文档ID
     */
    @Auditable(action = "DELETE", resourceType = "DOCUMENT")
    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, String>> deleteDocument(@PathVariable Long id) {
        documentService.deleteDocument(TenantContext.getTenantId(), id);
        return ResponseEntity.ok(Map.of("message", "文档已删除"));
    }

    /**
     * 重试文档处理（状态为 PROCESSING 或 FAILED 时可重试）
     *
     * @param id 文档ID
     */
    @Auditable(action = "RETRY", resourceType = "DOCUMENT")
    @PostMapping("/{id}/retry")
    public ResponseEntity<Map<String, Object>> retryDocument(@PathVariable Long id) {
        DocumentVO vo = documentService.retryDocument(TenantContext.getTenantId(), id);
        return ResponseEntity.ok(Map.of("message", "文档已重新提交处理", "document", vo));
    }

    /**
     * 健康检查
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of("status", "UP"));
    }
}
