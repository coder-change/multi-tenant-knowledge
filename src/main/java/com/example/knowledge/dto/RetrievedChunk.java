package com.example.knowledge.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class RetrievedChunk {
    private String chunkId;
    private String documentId;
    private String documentTitle;
    private String content;
    private float score;
    private float rerankScore;
    private float rrfScore;
    private int chunkIndex;
    private String sourceType;
}
