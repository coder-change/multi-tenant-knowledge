package com.example.knowledge.controller;

import com.example.knowledge.entity.Feedback;
import com.example.knowledge.service.FeedbackService;
import com.example.knowledge.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/feedback")
@RequiredArgsConstructor
public class FeedbackController {
    
    private final FeedbackService feedbackService;
    
    @PostMapping
    public ResponseEntity<Void> submit(@RequestBody Feedback feedback) {
        feedback.setTenantId(TenantContext.getTenantId());
        feedback.setUserId(TenantContext.getUserId());
        feedbackService.submit(feedback);
        return ResponseEntity.ok().build();
    }
}
