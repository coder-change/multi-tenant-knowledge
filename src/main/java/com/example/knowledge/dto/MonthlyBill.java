package com.example.knowledge.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 月度账单
 */
@Data
@Builder
public class MonthlyBill {
    private String tenantId;
    private String plan;
    private String month;           // yyyy-MM
    private long questionCount;
    private long uploadCount;
    private long totalTokens;

    private BigDecimal baseFee;     // 基础月费
    private BigDecimal usageFee;    // 按量计费
    private BigDecimal totalFee;    // 合计 = base + usage
}
