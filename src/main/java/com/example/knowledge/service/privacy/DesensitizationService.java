package com.example.knowledge.service.privacy;

import com.example.knowledge.dto.PiiDetectionResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 数据脱敏服务。
 * <p>
 * 支持多种脱敏策略：
 * <ul>
 *   <li>MASK（掩码）：138****1234</li>
 *   <li>TOKENIZE（Token化）：PERSON_001 / PHONE_001</li>
 *   <li>REDACT（删除）：直接替换为 [REDACTED]</li>
 * </ul>
 */
@Slf4j
@Service
public class DesensitizationService {

    private final AtomicInteger tokenCounter = new AtomicInteger(0);
    private final Map<String, String> tokenRegistry = new ConcurrentHashMap<>();

    /**
     * 对文本执行脱敏。
     *
     * @param text          原始文本
     * @param result        PII 检测结果
     * @param strategy      脱敏策略：MASK / TOKENIZE / REDACT
     * @return 脱敏后的文本
     */
    public String desensitize(String text, PiiDetectionResult result, Strategy strategy) {
        if (!result.isHasPii() || result.getItems().isEmpty()) {
            return text;
        }

        // 按位置倒序替换
        var items = new java.util.ArrayList<>(result.getItems());
        items.sort((a, b) -> Integer.compare(b.getEnd(), a.getEnd()));

        StringBuilder sb = new StringBuilder(text);
        for (PiiDetectionResult.PiiItem item : items) {
            String replacement = switch (strategy) {
                case MASK -> mask(item.getOriginal(), item.getType());
                case TOKENIZE -> tokenize(item.getOriginal(), item.getType());
                case REDACT -> "[REDACTED]";
            };
            sb.replace(item.getStart(), item.getEnd(), replacement);
        }

        return sb.toString();
    }

    /**
     * 从 Token 还原原始值（仅 TOKENIZE 策略有效）。
     */
    public String restore(String tokenizedText) {
        String result = tokenizedText;
        for (Map.Entry<String, String> entry : tokenRegistry.entrySet()) {
            result = result.replace(entry.getKey(), entry.getValue());
        }
        return result;
    }

    private String mask(String original, String type) {
        return switch (type) {
            case "PHONE" -> original.substring(0, 3) + "****" + original.substring(7);
            case "ID_CARD" -> original.substring(0, 4) + "**********" + original.substring(14);
            case "EMAIL" -> {
                int at = original.indexOf('@');
                yield original.charAt(0) + "***@" + original.substring(at + 1);
            }
            case "BANK_CARD" -> original.substring(0, 4) + " **** **** " + original.substring(original.length() - 4);
            case "EMPLOYEE_ID" -> "EMP***";
            default -> "***";
        };
    }

    private String tokenize(String original, String type) {
        String prefix = type.toLowerCase();
        int count = tokenCounter.incrementAndGet();
        String token = "[" + prefix.toUpperCase() + "_" + count + "]";
        tokenRegistry.put(token, original);
        return token;
    }

    public enum Strategy {
        MASK,      // 掩码：138****1234
        TOKENIZE,  // Token化：[PHONE_1]
        REDACT     // 删除：[REDACTED]
    }
}