package com.example.knowledge.dto;

import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class QaResponse {
    private String answer;
    private List<RetrievedChunk> sources;
    private double confidence;
    private long latencyMs;
}
