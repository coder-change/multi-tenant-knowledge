package com.example.knowledge.dto;

import lombok.Data;

/**
 * SSE 流式问答请求。
 */
@Data
public class SseChatRequest {
    private String question;
    private String sessionId;
    private boolean stream = true;
}
