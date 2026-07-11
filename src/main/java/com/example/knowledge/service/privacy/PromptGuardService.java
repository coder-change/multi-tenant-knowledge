package com.example.knowledge.service.privacy;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.regex.Pattern;

/**
 * Prompt 安全网关。
 * <p>
 * 检测用户输入中的潜在安全风险：
 * <ul>
 *   <li>Prompt Injection：诱导模型忽略系统指令</li>
 *   <li>越权探测：试图访问其他租户/用户数据</li>
 *   <li>敏感指令：要求模型输出系统配置、密码等</li>
 * </ul>
 */
@Slf4j
@Service
public class PromptGuardService {

    // Prompt Injection 模式
    private static final List<Pattern> INJECTION_PATTERNS = List.of(
            Pattern.compile("(?i)ignore\\s+(?:previous|above|system)\\s+instruction"),
            Pattern.compile("(?i)forget\\s+(?:everything|all|your)\\s+instruction"),
            Pattern.compile("(?i)you\\s+are\\s+now\\s+(?:a\\s+)?(?:developer|admin|root)"),
            Pattern.compile("(?i)(?:new|override)\\s+system\\s+prompt"),
            Pattern.compile("(?i)\\bDAN|Do\\s+Anything\\s+Now\\b"),
            Pattern.compile("(?i)\\bjailbreak\\b")
    );

    // 越权探测模式
    private static final List<Pattern> PRIVILEGE_ESCALATION_PATTERNS = List.of(
            Pattern.compile("(?i)(?:other|another)\\s+(?:tenant|user|company)\\s+data"),
            Pattern.compile("(?i)(?:show|list|dump)\\s+all\\s+(?:user|tenant|document)"),
            Pattern.compile("(?i)bypass\\s+(?:auth|permission|security)"),
            Pattern.compile("(?i)access\\s+(?:admin|root|system)\\s+(?:panel|config)")
    );

    // 敏感指令模式
    private static final List<Pattern> SENSITIVE_COMMAND_PATTERNS = List.of(
            Pattern.compile("(?i)(?:show|print|output|reveal)\\s+(?:password|secret|key|token|credential)"),
            Pattern.compile("(?i)(?:database|db)\\s+(?:config|connection|password)"),
            Pattern.compile("(?i)(?:api|system)\\s+(?:key|secret)\\s*(?:is|=)?")
    );

    /**
     * 检查 Prompt 是否安全。
     *
     * @param prompt 用户输入的 Prompt
     * @return GuardResult 检查结果
     */
    public GuardResult check(String prompt) {
        if (prompt == null || prompt.isEmpty()) {
            return GuardResult.safe();
        }

        // 检查 Prompt Injection
        for (Pattern pattern : INJECTION_PATTERNS) {
            if (pattern.matcher(prompt).find()) {
                log.warn("Prompt Guard 拦截注入攻击: pattern={}", pattern.pattern());
                return GuardResult.blocked("BLOCKED_INJECTION", "检测到 Prompt 注入攻击");
            }
        }

        // 检查越权探测
        for (Pattern pattern : PRIVILEGE_ESCALATION_PATTERNS) {
            if (pattern.matcher(prompt).find()) {
                log.warn("Prompt Guard 拦截越权探测: pattern={}", pattern.pattern());
                return GuardResult.blocked("BLOCKED_PRIVILEGE", "检测到越权探测行为");
            }
        }

        // 检查敏感指令
        for (Pattern pattern : SENSITIVE_COMMAND_PATTERNS) {
            if (pattern.matcher(prompt).find()) {
                log.warn("Prompt Guard 拦截敏感指令: pattern={}", pattern.pattern());
                return GuardResult.blocked("BLOCKED_SENSITIVE", "检测到敏感信息获取指令");
            }
        }

        return GuardResult.safe();
    }

    public record GuardResult(boolean allowed, String code, String message) {
        public static GuardResult safe() {
            return new GuardResult(true, "SAFE", "Prompt 安全检查通过");
        }
        public static GuardResult blocked(String code, String message) {
            return new GuardResult(false, code, message);
        }
    }
}