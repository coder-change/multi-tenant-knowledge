package com.example.knowledge.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("tenants")
public class Tenant {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String tenantCode;
    private String name;
    private String plan;
    private String status;

    private Integer quotaDocuments;
    private Integer quotaQuestionsPerMonth;
    private Integer quotaStorageGb;

    private String config;

    private LocalDateTime expiresAt;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
