package com.example.knowledge.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.knowledge.entity.Feedback;
import com.example.knowledge.mapper.FeedbackMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class FeedbackService {
    
    private final FeedbackMapper feedbackMapper;
    
    /**
     * 提交反馈（幂等：同一 message_id 同一用户最多一条，重复提交则更新）。
     */
    public void submit(Feedback feedback) {
        Feedback existing = feedbackMapper.selectOne(
                new LambdaQueryWrapper<Feedback>()
                        .eq(Feedback::getTenantId, feedback.getTenantId())
                        .eq(Feedback::getUserId, feedback.getUserId())
                        .eq(Feedback::getMessageId, feedback.getMessageId())
                        .last("LIMIT 1")
        );
        
        if (existing != null) {
            log.info("反馈已存在，更新: messageId={}", feedback.getMessageId());
            feedback.setId(existing.getId());
            feedbackMapper.updateById(feedback);
            return;
        }
        feedbackMapper.insert(feedback);
        log.info("反馈已保存: messageId={}, rating={}", feedback.getMessageId(), feedback.getRating());
    }
}
