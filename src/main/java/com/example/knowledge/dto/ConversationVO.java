package com.example.knowledge.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
public class ConversationVO {
    private Long id;
    private String title;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<MessageVO> messages;
    
    @Data
    @Builder
    public static class MessageVO {
        private Long id;
        private String role;
        private String content;
        private String modelName;
        private Integer totalTokens;
        private Integer latencyMs;
        private LocalDateTime createdAt;
    }
}