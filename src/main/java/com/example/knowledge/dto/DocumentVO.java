package com.example.knowledge.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class DocumentVO {
    private Long id;
    private String title;
    private String fileType;
    private Long fileSize;
    private String status;
    /** 状态中文说明（由后端枚举提供） */
    private String statusLabel;
    private Integer chunkCount;
    private LocalDateTime createdAt;
}
