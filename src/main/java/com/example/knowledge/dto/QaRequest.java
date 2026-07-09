package com.example.knowledge.dto;

import lombok.Data;

import java.util.List;

@Data
public class QaRequest {
    private String question;
    private List<String> history;
    private String sessionId;
}
