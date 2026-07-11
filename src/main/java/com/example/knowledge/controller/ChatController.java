package com.example.knowledge.controller;

import com.example.knowledge.aspect.Auditable;
import com.example.knowledge.dto.QaRequest;
import com.example.knowledge.dto.QaResponse;
import com.example.knowledge.dto.SseChatRequest;
import com.example.knowledge.service.ConversationService;
import com.example.knowledge.service.QaService;
import com.example.knowledge.service.SseChatService;
import com.example.knowledge.tenant.TenantContext;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Slf4j
@RestController
@RequestMapping("/api/v1/chat")
@RequiredArgsConstructor
public class ChatController {
    
    private final QaService qaService;
    private final SseChatService sseChatService;
    private final ConversationService conversationService;
    
    @Auditable(action = "CHAT", resourceType = "CHAT", logResult = false)
    @PostMapping("/ask")
    public ResponseEntity<QaResponse> ask(@RequestBody QaRequest request,
                                          HttpServletRequest httpRequest) {
        String tenantId = TenantContext.getTenantId();
        Long userId = TenantContext.getUserId();
        
        log.info("收到问答请求: question={}, sessionId={}, tenant={}",
                request.getQuestion(), request.getSessionId(), tenantId);
        
        QaResponse response = qaService.ask(request, httpRequest);
        return ResponseEntity.ok(response);
    }
    
    @Auditable(action = "CHAT_STREAM", resourceType = "CHAT", logResult = false)
    @PostMapping(value = "/ask/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter askStream(@RequestBody SseChatRequest request,
                                HttpServletRequest httpRequest) {
        String tenantId = TenantContext.getTenantId();
        Long userId = TenantContext.getUserId();
        
        log.info("收到流式问答请求: question={}, sessionId={}, tenant={}",
                request.getQuestion(), request.getSessionId(), tenantId);
        
        return sseChatService.streamAsk(request, httpRequest);
    }
}
