package com.example.knowledge.dto.rerank;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BgeRerankRequest {
    private String model;
    private String query;
    private List<String> documents;
    private Integer top_n;
    private Boolean return_documents;
}
