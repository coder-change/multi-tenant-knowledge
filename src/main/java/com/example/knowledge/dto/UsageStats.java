package com.example.knowledge.dto;

import lombok.Builder;
import lombok.Data;

/**
 * 用量统计（某时间区间）
 */
@Data
@Builder
public class UsageStats {
    private String tenantId;
    private long questionCount;
    private long uploadCount;
    private long totalTokens;
    private String periodStart;
    private String periodEnd;
}
