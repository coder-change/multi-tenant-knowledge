package com.example.knowledge.dto;

import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * PII（敏感信息）识别结果。
 */
@Data
@Builder
public class PiiDetectionResult {
    
    /** 是否检测到敏感信息 */
    private boolean hasPii;
    
    /** 检测到的敏感项列表 */
    private List<PiiItem> items;
    
    /** 脱敏后的文本 */
    private String sanitizedText;
    
    @Data
    @Builder
    public static class PiiItem {
        /** 敏感信息类型：PHONE/ID_CARD/EMAIL/ADDRESS/EMPLOYEE_ID/BANK_CARD */
        private String type;
        /** 匹配的原始文本 */
        private String original;
        /** 在文本中的起始位置 */
        private int start;
        /** 在文本中的结束位置 */
        private int end;
    }
}