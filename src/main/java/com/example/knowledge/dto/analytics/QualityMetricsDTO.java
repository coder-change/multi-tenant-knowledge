package com.example.knowledge.dto.analytics;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class QualityMetricsDTO {
    private long totalQuestions;       // 总问答数
    private long answeredQuestions;    // 有答案（命中文档）数
    private long noAnswerQuestions;    // 未命中（chunks 为空）数
    private double answerRate;         // 命中率（百分比）
    private double noAnswerRate;       // 无答案率（百分比）
    private double avgConfidence;      // 平均置信度
    private double avgLatencyMs;       // 平均延迟
    private double avgTokens;          // 平均 token 数
}
