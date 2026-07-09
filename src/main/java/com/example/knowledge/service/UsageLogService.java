package com.example.knowledge.service;

import com.example.knowledge.entity.UsageLog;
import com.example.knowledge.mapper.UsageLogMapper;
import com.example.knowledge.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 用量记录服务：统一记录 UPLOAD / ASK 等操作的资源消耗，作为配额校验和计费依据。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UsageLogService {

    private final UsageLogMapper usageLogMapper;

    // @Async("documentProcessorExecutor")
    public void recordAsync(String tenantId, Long userId, String operation,
                            int tokensUsed, int embeddingTokens, int documentsCount,
                            BigDecimal cost) {
        UsageLog entry = new UsageLog();
        entry.setTenantId(tenantId);
        entry.setUserId(userId);
        entry.setOperation(operation);
        entry.setTokensUsed(tokensUsed);
        entry.setEmbeddingTokens(embeddingTokens);
        entry.setDocumentsCount(documentsCount);
        entry.setCost(cost != null ? cost : BigDecimal.ZERO);
        entry.setCreatedAt(LocalDateTime.now());
        try {
            usageLogMapper.insert(entry);
        } catch (Exception e) {
            log.error("用量记录失败: tenant={}, op={}", tenantId, operation, e);
        }
    }

    /** 快捷：记录一次问答 */
    public void recordAsk(String tenantId, Long userId, int tokensUsed, BigDecimal cost) {
        recordAsync(tenantId, userId, "ASK", tokensUsed, 0, 0, cost);
    }

    /** 快捷：记录一次上传 */
    public void recordUpload(String tenantId, Long userId) {
        recordAsync(tenantId, userId, "UPLOAD", 0, 0, 1, BigDecimal.ZERO);
    }
}
