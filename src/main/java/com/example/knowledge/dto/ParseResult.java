package com.example.knowledge.dto;

import lombok.Builder;
import lombok.Data;

import java.util.List;
import java.util.Map;

@Data
@Builder
public class ParseResult {
    private String text;
    private String title;
    private Map<String, Object> metadata;
    private List<String> errors;
}
