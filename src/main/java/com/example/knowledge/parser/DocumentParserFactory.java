package com.example.knowledge.parser;

import com.example.knowledge.exception.BusinessException;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
public class DocumentParserFactory {

    private final Map<String, DocumentParser> parserMap = new HashMap<>();

    public DocumentParserFactory(List<DocumentParser> parsers) {
        for (DocumentParser parser : parsers) {
            for (String type : parser.getSupportedTypes()) {
                parserMap.put(type.toLowerCase(), parser);
            }
        }
    }

    public DocumentParser getParser(String fileType) {
        DocumentParser parser = parserMap.get(fileType.toLowerCase());
        if (parser == null) {
            throw new BusinessException("不支持的文件类型: " + fileType);
        }
        return parser;
    }
}
