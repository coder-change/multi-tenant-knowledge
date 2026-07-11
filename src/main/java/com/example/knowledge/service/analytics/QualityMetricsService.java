package com.example.knowledge.service.analytics;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.knowledge.dto.analytics.QualityMetricsDTO;
import com.example.knowledge.entity.ConversationMessage;
import com.example.knowledge.mapper.ConversationMessageMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 答案质量指标聚合服务。
 * <p>
 * 从 conversation_messages 表聚合统计：命中率、无答案率、平均延迟、平均 token。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class QualityMetricsService {
    
    private final ConversationMessageMapper messageMapper;
    
    private static final String NO_ANSWER_MARKER = "未检索到相关文档";
    
    public QualityMetricsDTO calculate(String tenantId, LocalDateTime start, LocalDateTime end) {
        LambdaQueryWrapper<ConversationMessage> qw = new LambdaQueryWrapper<>();
        qw.eq(ConversationMessage::getTenantId, tenantId)
                .eq(ConversationMessage::getRole, "assistant")
                .between(ConversationMessage::getCreatedAt, start, end);
        
        List<ConversationMessage> msgs = messageMapper.selectList(qw);
        
        long total = msgs.size();
        long noAnswer = msgs.stream()
                                .filter(m -> m.getContent() != null && m.getContent().contains(NO_ANSWER_MARKER))
                                .count();
        long answered = total - noAnswer;
        
        double avgLatency = msgs.stream()
                                    .filter(m -> m.getLatencyMs() != null)
                                    .mapToInt(ConversationMessage::getLatencyMs)
                                    .average().orElse(0);
        
        double avgTokens = msgs.stream()
                                   .filter(m -> m.getTotalTokens() != null)
                                   .mapToInt(ConversationMessage::getTotalTokens)
                                   .average().orElse(0);
        
        // 置信度字段当前未在 ConversationMessage 中持久化，暂时返回 0
        // 后续可在 saveAssistantMessage 时保存 confidence
        return QualityMetricsDTO.builder()
                       .totalQuestions(total)
                       .answeredQuestions(answered)
                       .noAnswerQuestions(noAnswer)
                       .answerRate(total > 0 ? round(answered * 100.0 / total) : 0)
                       .noAnswerRate(total > 0 ? round(noAnswer * 100.0 / total) : 0)
                       .avgConfidence(0)
                       .avgLatencyMs(round(avgLatency))
                       .avgTokens(round(avgTokens))
                       .build();
    }
    
    private double round(double v) {
        return BigDecimal.valueOf(v).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }
}
