package com.example.knowledge.parser;

import com.example.knowledge.dto.ParseResult;
import com.example.knowledge.exception.BusinessException;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ooxml.POIXMLProperties;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class WordParser implements DocumentParser {

    @Override
    public List<String> getSupportedTypes() {
        return Arrays.asList("doc", "docx");
    }

    @Override
    public ParseResult parse(byte[] content, String filename) {
        StringBuilder text = new StringBuilder();
        String title = filename;

        try (ByteArrayInputStream is = new ByteArrayInputStream(content)) {
            XWPFDocument document = new XWPFDocument(is);

            POIXMLProperties props = document.getProperties();
            if (props.getCoreProperties() != null &&
                    StringUtils.hasText(props.getCoreProperties().getTitle())) {
                title = props.getCoreProperties().getTitle();
            }

            for (XWPFParagraph paragraph : document.getParagraphs()) {
                String paragraphText = paragraph.getText().trim();
                if (StringUtils.hasText(paragraphText)) {
                    text.append(paragraphText).append("\n");
                }
            }

            for (XWPFTable table : document.getTables()) {
                text.append("\n--- 表格 ---\n");
                for (XWPFTableRow row : table.getRows()) {
                    List<String> cells = new ArrayList<>();
                    for (XWPFTableCell cell : row.getTableCells()) {
                        cells.add(cell.getText().trim());
                    }
                    text.append(String.join(" | ", cells)).append("\n");
                }
            }

            Map<String, Object> metadata = new HashMap<>();
            metadata.put("paragraphs", document.getParagraphs().size());
            metadata.put("tables", document.getTables().size());

            return ParseResult.builder()
                    .text(text.toString().trim())
                    .title(title)
                    .metadata(metadata)
                    .errors(Collections.emptyList())
                    .build();

        } catch (IOException e) {
            throw new BusinessException("Word 解析失败", e);
        }
    }
}
