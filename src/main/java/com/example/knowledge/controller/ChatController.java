package com.example.knowledge.controller;

import com.example.knowledge.aspect.Auditable;
import com.example.knowledge.dto.QaRequest;
import com.example.knowledge.dto.QaResponse;
import com.example.knowledge.service.QaService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/v1/chat")
@RequiredArgsConstructor
public class ChatController {

    private final QaService qaService;

    @Auditable(action = "CHAT", resourceType = "CHAT", logResult = false)
    @PostMapping("/ask")
    public ResponseEntity<QaResponse> ask(@RequestBody QaRequest request) {
        log.info("收到问答请求: question={}", request.getQuestion());
        return ResponseEntity.ok(qaService.ask(request));
    }
}
