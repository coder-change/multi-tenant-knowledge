package com.example.knowledge.parser;

import com.example.knowledge.dto.ParseResult;

import java.util.List;

public interface DocumentParser {

    List<String> getSupportedTypes();

    ParseResult parse(byte[] content, String filename);
}
