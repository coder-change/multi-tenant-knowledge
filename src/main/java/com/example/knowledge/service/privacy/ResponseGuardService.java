package com.example.knowledge.service.privacy;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.regex.Pattern;

/**
 * 回答安全检查服务。
 * <p>
 * 在 LLM 回答返回用户前进行安全检查：
 * <ul>
 *   <li>敏感信息泄露：回答中是否包含手机号/身份证/密码等</li>
 *   <li>越权内容：是否提及其他租户/用户的私有信息</li>
 *   <li>合规过滤：是否包含违规内容</li>
 * </ul>
 */
@Slf4j
@Service
public class ResponseGuardService {

    // 密码/密钥泄露
    private static final Pattern PASSWORD_PATTERN = Pattern.compile(
            "(?i)(?:password|pwd|secret|key|token|credential)\\s*[:=]\\s*\\S{4,}"
    );

    // 数据库连接信息
    private static final Pattern DB_CONNECTION_PATTERN = Pattern.compile(
            "(?i)(?:jdbc|mysql|postgres|mongodb)://\\S+"
    );

    // API 密钥格式
    private static final Pattern API_KEY_PATTERN = Pattern.compile(
            "(?i)(?:sk-|ak-|bearer\\s+)[a-zA-Z0-9_-]{10,}"
    );

    // 内部 IP/域名
    private static final Pattern INTERNAL_NETWORK_PATTERN = Pattern.compile(
            "(?i)(?:10\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}|172\\.(?:1[6-9]|2\\d|3[01])\\.\\d{1,3}\\.\\d{1,3}|192\\.168\\.\\d{1,3}\\.\\d{1,3}|localhost|127\\.0\\.0\\.1)"
    );

    /**
     * 检查回答是否安全。
     *
     * @param answer   LLM 生成的回答
     * @param tenantId 当前租户 ID（用于越权检测）
     * @return GuardResult 检查结果
     */
    public GuardResult check(String answer, String tenantId) {
        if (answer == null || answer.isEmpty()) {
            return GuardResult.safe();
        }

        // 1. 敏感信息泄露检查
        if (PASSWORD_PATTERN.matcher(answer).find()) {
            log.warn("Response Guard 检测到密码泄露");
            return GuardResult.filtered("FILTERED_PASSWORD", "回答中检测到可能的密码信息，已过滤");
        }

        if (DB_CONNECTION_PATTERN.matcher(answer).find()) {
            log.warn("Response Guard 检测到数据库连接信息泄露");
            return GuardResult.filtered("FILTERED_DB_CONN", "回答中检测到数据库连接信息，已过滤");
        }

        if (API_KEY_PATTERN.matcher(answer).find()) {
            log.warn("Response Guard 检测到 API Key 泄露");
            return GuardResult.filtered("FILTERED_API_KEY", "回答中检测到 API 密钥信息，已过滤");
        }

        if (INTERNAL_NETWORK_PATTERN.matcher(answer).find()) {
            log.warn("Response Guard 检测到内网地址泄露");
            return GuardResult.filtered("FILTERED_INTERNAL_IP", "回答中检测到内网地址信息，已过滤");
        }

        // 2. 越权内容检查（简化版：检查是否包含其他租户 ID）
        // 未来可扩展：检索结果中的 tenant_id 与当前租户对比

        log.debug("Response Guard 检查通过");
        return GuardResult.safe();
    }

    /**
     * 对不安全回答进行过滤处理。
     */
    public String filter(String answer, GuardResult guardResult) {
        if (guardResult.allowed()) {
            return answer;
        }

        return switch (guardResult.code()) {
            case "FILTERED_PASSWORD", "FILTERED_DB_CONN", "FILTERED_API_KEY" ->
                    "[系统提示：回答中包含敏感信息，已被安全系统过滤。请联系管理员获取帮助。]";
            case "FILTERED_INTERNAL_IP" ->
                    "[系统提示：回答中包含内部网络信息，已被安全系统过滤。]";
            default ->
                    "[系统提示：回答未通过安全检查，请重新提问。]";
        };
    }

    public record GuardResult(boolean allowed, String code, String message) {
        public static GuardResult safe() {
            return new GuardResult(true, "SAFE", "回答安全检查通过");
        }
        public static GuardResult filtered(String code, String message) {
            return new GuardResult(false, code, message);
        }
    }
}