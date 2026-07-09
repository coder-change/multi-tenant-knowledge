package com.example.knowledge.parser;

import com.example.knowledge.dto.ParseResult;
import com.example.knowledge.exception.BusinessException;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentInformation;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class PdfParser implements DocumentParser {

    @Override
    public List<String> getSupportedTypes() {
        return Arrays.asList("pdf");
    }

    @Override
    public ParseResult parse(byte[] content, String filename) {
        StringBuilder text = new StringBuilder();
        List<String> errors = new ArrayList<>();
        String title = filename;

        try (PDDocument document = Loader.loadPDF(content)) {
            PDDocumentInformation info = document.getDocumentInformation();
            if (info.getTitle() != null && !info.getTitle().isEmpty()) {
                title = info.getTitle();
            }

            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);

            for (int i = 1; i <= document.getNumberOfPages(); i++) {
                try {
                    stripper.setStartPage(i);
                    stripper.setEndPage(i);
                    String pageText = stripper.getText(document);
                    if (pageText != null && !pageText.trim().isEmpty()) {
                        text.append("\n--- Page ").append(i).append(" ---\n");
                        text.append(pageText);
                    }
                } catch (Exception e) {
                    log.warn("PDF 第 {} 页解析失败", i, e);
                    errors.add("第 " + i + " 页解析失败: " + e.getMessage());
                }
            }

            Map<String, Object> metadata = new HashMap<>();
            metadata.put("pages", document.getNumberOfPages());
            metadata.put("author", info.getAuthor());

            return ParseResult.builder()
                    .text(text.toString().trim())
                    .title(title)
                    .metadata(metadata)
                    .errors(errors)
                    .build();

        } catch (IOException e) {
            throw new BusinessException("PDF 解析失败", e);
        }
    }
}
