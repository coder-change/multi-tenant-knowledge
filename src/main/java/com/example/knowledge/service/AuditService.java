package com.example.knowledge.service;

import com.example.knowledge.entity.AuditLog;
import com.example.knowledge.mapper.AuditLogMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * 审计日志服务。
 *
 * 关键操作同步落库，普通操作异步落库，保证审计失败不影响主流程。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuditService {

    private final AuditLogMapper auditLogMapper;

    public void log(AuditLog entry) {
        try {
            auditLogMapper.insert(entry);
        } catch (Exception e) {
            // 审计失败不能阻断主流程，仅记录错误
            log.error("审计日志落库失败: action={}", entry.getAction(), e);
        }
    }

    @Async("documentProcessorExecutor")
    public void logAsync(AuditLog entry) {
        log(entry);
    }

    /** 快捷：记录问答 */
    public void logChat(String tenantId, Long userId, String username,
                        String question, String answer, List<String> sources) {
        logAsync(AuditLog.builder()
                .tenantId(tenantId)
                .userId(userId)
                .username(username)
                .action("CHAT")
                .resourceType("CHAT")
                .success(1)
                .details(toJson(Map.of(
                        "question", question,
                        "sources", sources != null ? sources.size() : 0
                )))
                .build());
    }

    /** 快捷：记录文档操作 */
    public void logDocument(String tenantId, Long userId, String username,
                            String action, String documentId, String documentTitle) {
        logAsync(AuditLog.builder()
                .tenantId(tenantId)
                .userId(userId)
                .username(username)
                .action(action)
                .resourceType("DOCUMENT")
                .resourceId(documentId)
                .success(1)
                .details(toJson(Map.of("title", documentTitle != null ? documentTitle : "")))
                .build());
    }

    private String toJson(Object obj) {
        try {
            return new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(obj);
        } catch (Exception e) {
            return String.valueOf(obj);
        }
    }
}
