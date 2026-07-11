package com.example.knowledge.controller;

import com.example.knowledge.dto.ConversationVO;
import com.example.knowledge.service.ConversationService;
import com.example.knowledge.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/conversations")
@RequiredArgsConstructor
public class ConversationController {
    
    private final ConversationService conversationService;
    
    @GetMapping
    public ResponseEntity<List<ConversationVO>> list(
            @RequestParam(defaultValue = "20") int limit) {
        String tenantId = TenantContext.getTenantId();
        Long userId = TenantContext.getUserId();
        return ResponseEntity.ok(
                conversationService.listConversations(tenantId, userId, limit)
        );
    }
    
    @GetMapping("/{id}")
    public ResponseEntity<ConversationVO> get(
            @PathVariable Long id) {
        String tenantId = TenantContext.getTenantId();
        Long userId = TenantContext.getUserId();
        ConversationVO vo = conversationService.getConversationWithMessages(id, tenantId, userId);
        if (vo == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(vo);
    }
    
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        String tenantId = TenantContext.getTenantId();
        Long userId = TenantContext.getUserId();
        conversationService.deleteConversation(id, tenantId, userId);
        return ResponseEntity.ok().build();
    }
}