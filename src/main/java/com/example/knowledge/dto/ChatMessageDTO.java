package com.example.knowledge.dto;

import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * 编排层内部使用的消息传输对象。
 */
@Data
@Builder
public class ChatMessageDTO {
    private String role;          // user / assistant / system
    private String content;
    private String sanitizedContent;
    private List<String> retrievedChunkIds;
    private String modelName;
    private Integer totalTokens;
    private Integer latencyMs;
}