package com.example.knowledge.service.analytics;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.knowledge.dto.analytics.HotQuestionDTO;
import com.example.knowledge.entity.ConversationMessage;
import com.example.knowledge.mapper.ConversationMessageMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 热点问题分析服务。
 * <p>
 * 按问题前 20 字聚类统计（企业级可用 Embedding 聚类或 LDA，此处做简化实现）。
 */
@Service
@RequiredArgsConstructor
public class HotQuestionService {
    
    private final ConversationMessageMapper messageMapper;
    
    public List<HotQuestionDTO> getHotQuestions(String tenantId, LocalDateTime start,
                                                LocalDateTime end, int topN) {
        LambdaQueryWrapper<ConversationMessage> qw = new LambdaQueryWrapper<>();
        qw.eq(ConversationMessage::getTenantId, tenantId)
                .eq(ConversationMessage::getRole, "user")
                .between(ConversationMessage::getCreatedAt, start, end);
        
        List<ConversationMessage> msgs = messageMapper.selectList(qw);
        
        // 按问题前 20 字聚类
        Map<String, List<ConversationMessage>> grouped = msgs.stream()
                                                                 .collect(Collectors.groupingBy(m -> {
                                                                     String q = m.getContent() != null ? m.getContent() : "";
                                                                     return q.length() > 20 ? q.substring(0, 20) : q;
                                                                 }));
        
        return grouped.entrySet().stream()
                       .map(e -> {
                           List<ConversationMessage> list = e.getValue();
                           long noAns = list.stream()
                                                .filter(m -> m.getContent() != null && m.getContent().contains("未检索到"))
                                                .count();
                           double avgLat = list.stream()
                                                   .filter(m -> m.getLatencyMs() != null)
                                                   .mapToInt(ConversationMessage::getLatencyMs)
                                                   .average().orElse(0);
                           return HotQuestionDTO.builder()
                                          .questionKeyword(e.getKey())
                                          .count(list.size())
                                          .avgLatencyMs(Math.round(avgLat * 100.0) / 100.0)
                                          .noAnswerCount(noAns)
                                          .build();
                       })
                       .sorted(Comparator.comparingLong(HotQuestionDTO::getCount).reversed())
                       .limit(topN)
                       .collect(Collectors.toList());
    }
}
