package com.example.knowledge.controller;

import com.example.knowledge.config.PlanProperties;
import com.example.knowledge.dto.MonthlyBill;
import com.example.knowledge.dto.UsageStats;
import com.example.knowledge.service.BillingService;
import com.example.knowledge.service.QuotaService;
import com.example.knowledge.service.UsageQueryService;
import com.example.knowledge.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 用量与账单查询接口（租户管理员可查本租户）。
 */
@RestController
@RequestMapping("/api/v1/billing")
@RequiredArgsConstructor
public class BillingController {

    private final BillingService billingService;
    private final UsageQueryService usageQueryService;
    private final QuotaService quotaService;

    /** 当前自然月用量 */
    @GetMapping("/usage")
    public ResponseEntity<UsageStats> currentUsage() {
        String tenantId = TenantContext.getTenantId();
        return ResponseEntity.ok(usageQueryService.currentMonthStats(tenantId));
    }

    /** 指定月份用量（yyyy-mm） */
    @GetMapping("/usage/{year}/{month}")
    public ResponseEntity<UsageStats> monthlyUsage(@PathVariable int year, @PathVariable int month) {
        String tenantId = TenantContext.getTenantId();
        return ResponseEntity.ok(usageQueryService.monthlyStats(tenantId, year, month));
    }

    /** 当前自然月账单 */
    @GetMapping("/bill")
    public ResponseEntity<MonthlyBill> currentBill() {
        String tenantId = TenantContext.getTenantId();
        return ResponseEntity.ok(billingService.currentMonthBill(tenantId));
    }

    /** 指定月份账单 */
    @GetMapping("/bill/{year}/{month}")
    public ResponseEntity<MonthlyBill> monthlyBill(@PathVariable int year, @PathVariable int month) {
        String tenantId = TenantContext.getTenantId();
        return ResponseEntity.ok(billingService.calculateMonthlyBill(tenantId, year, month));
    }

    /** 当前套餐与配额 */
    @GetMapping("/plan")
    public ResponseEntity<Map<String, Object>> currentPlan() {
        PlanProperties.PlanConfig plan = quotaService.currentPlan();
        return ResponseEntity.ok(Map.of(
                "quotaDocuments", plan.getQuotaDocuments() == null ? "unlimited" : plan.getQuotaDocuments(),
                "quotaStorageGb", plan.getQuotaStorageGb() == null ? "unlimited" : plan.getQuotaStorageGb(),
                "quotaQuestionsPerMonth", plan.getQuotaQuestionsPerMonth() == null ? "unlimited" : plan.getQuotaQuestionsPerMonth(),
                "baseFeeMonthly", plan.getBaseFeeMonthly(),
                "pricePer1kTokens", plan.getPricePer1kTokens()
        ));
    }
}
