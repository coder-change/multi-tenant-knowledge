package com.example.knowledge.controller;

import com.example.knowledge.dto.analytics.HotQuestionDTO;
import com.example.knowledge.dto.analytics.QualityMetricsDTO;
import com.example.knowledge.service.analytics.HotQuestionService;
import com.example.knowledge.service.analytics.QualityMetricsService;
import com.example.knowledge.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 质量运营分析接口。
 */
@RestController
@RequestMapping("/api/v1/analytics")
@RequiredArgsConstructor
public class AnalyticsController {
    
    private final QualityMetricsService qualityMetricsService;
    private final HotQuestionService hotQuestionService;
    
    /**
     * 答案质量指标（命中率、无答案率、平均延迟、平均 token）。
     * 时间范围默认最近 7 天。
     */
    @GetMapping("/metrics")
    public ResponseEntity<QualityMetricsDTO> metrics(
            @RequestParam(required = false) String start,
            @RequestParam(required = false) String end) {
        String tenantId = TenantContext.getTenantId();
        LocalDateTime s = start != null ? LocalDateTime.parse(start) : LocalDateTime.now().minusDays(7);
        LocalDateTime e = end != null ? LocalDateTime.parse(end) : LocalDateTime.now();
        return ResponseEntity.ok(qualityMetricsService.calculate(tenantId, s, e));
    }
    
    /**
     * 热点问题 TopN。
     */
    @GetMapping("/hot-questions")
    public ResponseEntity<List<HotQuestionDTO>> hotQuestions(
            @RequestParam(defaultValue = "10") int topN,
            @RequestParam(required = false) String start,
            @RequestParam(required = false) String end) {
        String tenantId = TenantContext.getTenantId();
        LocalDateTime s = start != null ? LocalDateTime.parse(start) : LocalDateTime.now().minusDays(7);
        LocalDateTime e = end != null ? LocalDateTime.parse(end) : LocalDateTime.now();
        return ResponseEntity.ok(hotQuestionService.getHotQuestions(tenantId, s, e, topN));
    }
}
