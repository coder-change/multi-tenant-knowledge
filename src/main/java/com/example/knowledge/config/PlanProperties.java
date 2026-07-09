package com.example.knowledge.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.math.BigDecimal;
import java.util.Map;

/**
 * 套餐配额与定价配置。
 *
 * 绑定 application.yml 中 billing.plans.* 配置。
 * quota 值为 null 表示「无限制」（Enterprise）。
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "billing")
public class PlanProperties {

    /** key = 套餐名（FREE/PRO/ENTERPRISE），不区分大小写 */
    private Map<String, PlanConfig> plans;

    @Data
    public static class PlanConfig {
        /** 文档数配额，null=无限 */
        private Integer quotaDocuments;
        /** 存储配额（GB），null=无限 */
        private Integer quotaStorageGb;
        /** 月问答数配额，null=无限 */
        private Integer quotaQuestionsPerMonth;

        /** 基础月费（元） */
        private BigDecimal baseFeeMonthly;
        /** 每 1k token 单价（元），按量计费用 */
        private BigDecimal pricePer1kTokens;
    }

    /**
     * 按套餐名取配置（大小写不敏感），找不到则回退 FREE。
     */
    public PlanConfig resolve(String plan) {
        if (plans == null || plans.isEmpty()) {
            return null;
        }
        for (Map.Entry<String, PlanConfig> e : plans.entrySet()) {
            if (e.getKey().equalsIgnoreCase(plan)) {
                return e.getValue();
            }
        }
        return plans.get("FREE");
    }
}
