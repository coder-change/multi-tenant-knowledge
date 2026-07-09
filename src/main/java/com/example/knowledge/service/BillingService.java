package com.example.knowledge.service;

import com.example.knowledge.config.PlanProperties;
import com.example.knowledge.dto.MonthlyBill;
import com.example.knowledge.dto.UsageStats;
import com.example.knowledge.entity.Tenant;
import com.example.knowledge.mapper.TenantMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 计费服务：根据套餐与用量计算月度账单。
 *
 * 计费规则：
 *   - FREE：免费
 *   - PRO：基础月费 + 按 token 用量计费（pricePer1kTokens）
 *   - ENTERPRISE：包月（仅基础费，配额无限）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BillingService {

    private final PlanProperties planProperties;
    private final UsageQueryService usageQueryService;
    private final TenantMapper tenantMapper;

    /**
     * 计算某租户某月账单。
     *
     * @param tenantId tenant_code
     * @param year     年
     * @param month    月（1-12）
     */
    public MonthlyBill calculateMonthlyBill(String tenantId, int year, int month) {
        String planName = resolvePlanName(tenantId);
        PlanProperties.PlanConfig plan = planProperties.resolve(planName);

        UsageStats stats = usageQueryService.monthlyStats(tenantId, year, month);

        BigDecimal baseFee = plan != null && plan.getBaseFeeMonthly() != null
                ? plan.getBaseFeeMonthly() : BigDecimal.ZERO;

        BigDecimal usageFee = calculateUsageFee(plan, stats);

        return MonthlyBill.builder()
                .tenantId(tenantId)
                .plan(planName)
                .month(String.format("%04d-%02d", year, month))
                .questionCount(stats.getQuestionCount())
                .uploadCount(stats.getUploadCount())
                .totalTokens(stats.getTotalTokens())
                .baseFee(baseFee)
                .usageFee(usageFee)
                .totalFee(baseFee.add(usageFee))
                .build();
    }

    /** 当前自然月账单 */
    public MonthlyBill currentMonthBill(String tenantId) {
        java.time.LocalDate today = java.time.LocalDate.now();
        return calculateMonthlyBill(tenantId, today.getYear(), today.getMonthValue());
    }

    /** 计算单次问答的实时成本（用于 usage_log 落库） */
    public BigDecimal calculateAskCost(String tenantId, int tokensUsed) {
        PlanProperties.PlanConfig plan = planProperties.resolve(resolvePlanName(tenantId));
        if (plan == null || plan.getPricePer1kTokens() == null) {
            return BigDecimal.ZERO;
        }
        if (plan.getPricePer1kTokens().compareTo(BigDecimal.ZERO) <= 0 || tokensUsed <= 0) {
            return BigDecimal.ZERO;
        }
        return plan.getPricePer1kTokens()
                .multiply(BigDecimal.valueOf(tokensUsed))
                .divide(BigDecimal.valueOf(1000), 4, RoundingMode.HALF_UP);
    }

    private BigDecimal calculateUsageFee(PlanProperties.PlanConfig plan, UsageStats stats) {
        if (plan == null || plan.getPricePer1kTokens() == null
                || plan.getPricePer1kTokens().compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO;
        }
        // 每 1k token 单价
        return plan.getPricePer1kTokens()
                .multiply(BigDecimal.valueOf(stats.getTotalTokens()))
                .divide(BigDecimal.valueOf(1000), 4, RoundingMode.HALF_UP);
    }

    private String resolvePlanName(String tenantId) {
        if (tenantId == null) return "FREE";
        Tenant tenant = tenantMapper.selectOne(
                com.baomidou.mybatisplus.core.toolkit.Wrappers
                        .<Tenant>lambdaQuery()
                        .eq(Tenant::getTenantCode, tenantId)
                        .last("LIMIT 1"));
        return tenant != null && tenant.getPlan() != null ? tenant.getPlan() : "FREE";
    }
}
