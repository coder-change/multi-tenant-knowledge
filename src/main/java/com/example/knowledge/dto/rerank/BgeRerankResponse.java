package com.example.knowledge.dto.rerank;

import lombok.Data;
import java.util.List;

@Data
public class BgeRerankResponse {
    private String model;
    private List<Result> results;
    
    @Data
    public static class Result {
        private Integer index;
        private String document;
        private Double relevance_score;
    }
}
