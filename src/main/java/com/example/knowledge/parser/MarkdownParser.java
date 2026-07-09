package com.example.knowledge.parser;

import com.example.knowledge.dto.ParseResult;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class MarkdownParser implements DocumentParser {

    @Override
    public List<String> getSupportedTypes() {
        return Arrays.asList("md", "markdown", "txt");
    }

    @Override
    public ParseResult parse(byte[] content, String filename) {
        String text = new String(content, StandardCharsets.UTF_8);

        if (filename.endsWith(".md") || filename.endsWith(".markdown")) {
            text = cleanMarkdown(text);
        }

        return ParseResult.builder()
                .text(text)
                .title(extractTitle(text, filename))
                .metadata(Collections.emptyMap())
                .errors(Collections.emptyList())
                .build();
    }

    private String cleanMarkdown(String text) {
        return text
                .replaceAll("(?m)^#{1,6}\\s*", "")
                .replaceAll("\\*\\*|__", "")
                .replaceAll("`{1,3}", "")
                .replaceAll("!\\[.*?\\]\\(.*?\\)", "")
                .replaceAll("\\[(.*?)]\\(.*?\\)", "$1");
    }

    private String extractTitle(String text, String filename) {
        Matcher matcher = Pattern.compile("^#\\s*(.+)$", Pattern.MULTILINE).matcher(text);
        if (matcher.find()) {
            return matcher.group(1).trim();
        }
        return filename;
    }
}
