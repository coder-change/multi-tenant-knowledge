package com.example.knowledge.service.privacy;

import com.example.knowledge.dto.PiiDetectionResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 敏感信息识别服务（PII Detection）。
 * <p>
 * 基于正则表达式识别常见敏感信息类型：手机号、身份证、邮箱、银行卡、地址、员工号等。
 * 未来可扩展为 NLP 模型识别（如 Presidio / 自研 NER）。
 */
@Slf4j
@Service
public class PiiDetectionService {

    // 手机号（中国大陆）
    private static final Pattern PHONE_PATTERN = Pattern.compile(
            "(?<!\\d)1[3-9]\\d{9}(?!\\d)"
    );

    // 身份证号（18位，简化校验）
    private static final Pattern ID_CARD_PATTERN = Pattern.compile(
            "(?<!\\d)\\d{17}[\\dXx](?!\\d)"
    );

    // 邮箱
    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}"
    );

    // 银行卡号（16-19位数字）
    private static final Pattern BANK_CARD_PATTERN = Pattern.compile(
            "(?<!\\d)\\d{16,19}(?!\\d)"
    );

    // 员工号/工号（常见格式：EMP/工号前缀 + 数字）
    private static final Pattern EMPLOYEE_ID_PATTERN = Pattern.compile(
            "(?i)(?:emp|工号|员工号|staff)[-_:]?\\s*(\\d{3,10})"
    );

    /**
     * 检测文本中的敏感信息。
     *
     * @param text 原始文本
     * @return PiiDetectionResult 包含检测结果和脱敏后文本
     */
    public PiiDetectionResult detect(String text) {
        if (text == null || text.isEmpty()) {
            return PiiDetectionResult.builder()
                    .hasPii(false)
                    .items(new ArrayList<>())
                    .sanitizedText(text)
                    .build();
        }

        List<PiiDetectionResult.PiiItem> items = new ArrayList<>();

        detectPattern(text, PHONE_PATTERN, "PHONE", items);
        detectPattern(text, ID_CARD_PATTERN, "ID_CARD", items);
        detectPattern(text, EMAIL_PATTERN, "EMAIL", items);
        detectPattern(text, BANK_CARD_PATTERN, "BANK_CARD", items);
        detectPattern(text, EMPLOYEE_ID_PATTERN, "EMPLOYEE_ID", items);

        boolean hasPii = !items.isEmpty();
        String sanitizedText = hasPii ? applyMask(text, items) : text;

        log.debug("PII 检测完成: hasPii={}, items={}", hasPii, items.size());

        return PiiDetectionResult.builder()
                .hasPii(hasPii)
                .items(items)
                .sanitizedText(sanitizedText)
                .build();
    }

    private void detectPattern(String text, Pattern pattern, String type,
                                List<PiiDetectionResult.PiiItem> items) {
        Matcher matcher = pattern.matcher(text);
        while (matcher.find()) {
            items.add(PiiDetectionResult.PiiItem.builder()
                    .type(type)
                    .original(matcher.group())
                    .start(matcher.start())
                    .end(matcher.end())
                    .build());
        }
    }

    /**
     * 对检测到的敏感信息进行掩码替换。
     */
    private String applyMask(String text, List<PiiDetectionResult.PiiItem> items) {
        // 按位置倒序替换，避免位置偏移
        List<PiiDetectionResult.PiiItem> sorted = new ArrayList<>(items);
        sorted.sort((a, b) -> Integer.compare(b.getEnd(), a.getEnd()));

        StringBuilder sb = new StringBuilder(text);
        for (PiiDetectionResult.PiiItem item : sorted) {
            String replacement = mask(item.getOriginal(), item.getType());
            sb.replace(item.getStart(), item.getEnd(), replacement);
        }
        return sb.toString();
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
}