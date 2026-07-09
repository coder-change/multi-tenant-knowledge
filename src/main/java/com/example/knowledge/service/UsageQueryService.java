package com.example.knowledge.service;

import com.example.knowledge.dto.UsageStats;
import com.example.knowledge.mapper.UsageLogMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 用量统计服务：聚合 usage_logs 产出统计结果，供计费与看板使用。
 */
@Service
@RequiredArgsConstructor
public class UsageQueryService {

    private final UsageLogMapper usageLogMapper;

    /** 当前自然月用量 */
    public UsageStats currentMonthStats(String tenantId) {
        LocalDate today = LocalDate.now();
        LocalDateTime start = today.withDayOfMonth(1).atStartOfDay();
        LocalDateTime end = today.plusDays(1).atStartOfDay();
        return statsBetween(tenantId, start, end);
    }

    /** 指定月份用量（year-month） */
    public UsageStats monthlyStats(String tenantId, int year, int month) {
        LocalDate first = LocalDate.of(year, month, 1);
        LocalDate nextFirst = first.plusMonths(1);
        return statsBetween(tenantId, first.atStartOfDay(), nextFirst.atStartOfDay());
    }

    public UsageStats statsBetween(String tenantId, LocalDateTime start, LocalDateTime end) {
        long ask = usageLogMapper.countByOperation(tenantId, "ASK", start, end);
        long upload = usageLogMapper.countByOperation(tenantId, "UPLOAD", start, end);
        long tokens = usageLogMapper.sumTokensByOperation(tenantId, "ASK", start, end);

        return UsageStats.builder()
                .tenantId(tenantId)
                .questionCount(ask)
                .uploadCount(upload)
                .totalTokens(tokens)
                .periodStart(start.toString())
                .periodEnd(end.toString())
                .build();
    }
}
