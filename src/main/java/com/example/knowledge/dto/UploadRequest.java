package com.example.knowledge.dto;

import lombok.Builder;
import lombok.Data;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Data
@Builder
public class UploadRequest {
    private MultipartFile file;
    private String tenantId;
    private Long departmentId;
    private Long uploaderId;
    private String uploaderName;
    private List<String> tags;
}
