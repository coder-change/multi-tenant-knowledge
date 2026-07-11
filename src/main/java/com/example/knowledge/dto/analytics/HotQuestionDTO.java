package com.example.knowledge.dto.analytics;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class HotQuestionDTO {
    private String questionKeyword; // 聚类关键词（简化：取原始问题前 20 字）
    private long count;             // 出现次数
    private double avgLatencyMs;
    private long noAnswerCount;
}
