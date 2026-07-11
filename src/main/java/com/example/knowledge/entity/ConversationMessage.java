package com.example.knowledge.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("conversation_messages")
public class ConversationMessage {
    
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long conversationId;
    private String tenantId;
    private Long userId;
    private String role;
    private String content;
    private String sanitizedContent;
    private String modelName;
    private Integer promptTokens;
    private Integer completionTokens;
    private Integer totalTokens;
    private BigDecimal cost;
    private String retrievedChunkIds;
    private String promptTemplateVersion;
    private Integer latencyMs;
    private String status;
    private String errorMessage;
    private LocalDateTime createdAt;
}