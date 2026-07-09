package com.example.knowledge.service;

import com.example.knowledge.config.PlanProperties;
import com.example.knowledge.entity.Tenant;
import com.example.knowledge.exception.QuotaExceededException;
import com.example.knowledge.mapper.DocumentMapper;
import com.example.knowledge.mapper.TenantMapper;
import com.example.knowledge.mapper.UsageLogMapper;
import com.example.knowledge.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 配额校验服务。
 *
 * 配额来源：PlanProperties（按租户套餐 plan 解析），而非 Tenant 表硬编码字段，
 * 这样调价/调额度只需改配置无需迁移数据。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class QuotaService {

    private final TenantMapper tenantMapper;
    private final DocumentMapper documentMapper;
    private final UsageLogMapper usageLogMapper;
    private final PlanProperties planProperties;

    /** 校验文档数量配额（上传前调用） */
    public void checkDocumentQuota(String tenantId) {
        PlanProperties.PlanConfig plan = resolvePlan(tenantId);
        Integer limit = plan.getQuotaDocuments();
        if (limit == null) return; // 无限制

        long current = documentMapper.countByTenantId(tenantId);
        if (current >= limit) {
            throw new QuotaExceededException("文档数量已达配额上限：" + limit + "（当前 " + current + "）");
        }
    }

    /** 校验存储空间配额（上传前调用） */
    public void checkStorageQuota(String tenantId, long incomingFileSize) {
        PlanProperties.PlanConfig plan = resolvePlan(tenantId);
        Integer limitGb = plan.getQuotaStorageGb();
        if (limitGb == null) return;

        long used = documentMapper.sumFileSizeByTenantId(tenantId);
        long limitBytes = limitGb * 1024L * 1024L * 1024L;
        if (used + incomingFileSize > limitBytes) {
            throw new QuotaExceededException(
                    "存储空间不足：已用 " + (used / 1024 / 1024) + "MB，配额 " + limitGb + "GB");
        }
    }

    /** 校验月度问答配额（问答前调用） */
    public void checkMonthlyQuestionQuota(String tenantId) {
        PlanProperties.PlanConfig plan = resolvePlan(tenantId);
        Integer limit = plan.getQuotaQuestionsPerMonth();
        if (limit == null) return;

        LocalDateTime monthStart = LocalDate.now().withDayOfMonth(1).atStartOfDay();
        long used = usageLogMapper.countByTenantIdAndOperationAndCreatedAtAfter(
                tenantId, "ASK", monthStart);
        if (used >= limit) {
            throw new QuotaExceededException(
                    "本月问答次数已达上限：" + limit + "（已用 " + used + "）");
        }
    }

    /** 取当前请求租户的套餐配置 */
    public PlanProperties.PlanConfig currentPlan() {
        return resolvePlan(TenantContext.getTenantId());
    }

    private PlanProperties.PlanConfig resolvePlan(String tenantId) {
        String planName = "FREE";
        if (tenantId != null) {
            // tenantId 实际为 tenant_code（与 sys_users.tenant_id 一致）
            Tenant tenant = tenantMapper.selectOne(
                    com.baomidou.mybatisplus.core.toolkit.Wrappers
                            .<Tenant>lambdaQuery()
                            .eq(Tenant::getTenantCode, tenantId)
                            .last("LIMIT 1"));
            if (tenant != null && tenant.getPlan() != null) {
                planName = tenant.getPlan();
            }
        }
        PlanProperties.PlanConfig cfg = planProperties.resolve(planName);
        return cfg != null ? cfg : planProperties.resolve("FREE");
    }
}
