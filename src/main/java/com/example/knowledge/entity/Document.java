package com.example.knowledge.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("documents")
public class Document {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String tenantId;
    private Long departmentId;

    private String title;
    private String fileType;
    private Long fileSize;
    private String contentHash;
    private String storagePath;

    @TableField(typeHandler = org.apache.ibatis.type.StringTypeHandler.class)
    private String parsedText;

    private Long uploaderId;
    private String uploaderName;
    private String tags;
    private String status;
    private Integer chunkCount;
    private String errorMessage;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    private LocalDateTime indexedAt;

    @TableLogic
    @TableField(fill = FieldFill.INSERT)
    private Integer deleted;
}
