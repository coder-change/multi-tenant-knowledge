package com.example.knowledge.parser;

import com.example.knowledge.dto.ParseResult;
import com.example.knowledge.exception.BusinessException;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.stereotype.Component;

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
public class ExcelParser implements DocumentParser {

    @Override
    public List<String> getSupportedTypes() {
        return Arrays.asList("xls", "xlsx");
    }

    @Override
    public ParseResult parse(byte[] content, String filename) {
        StringBuilder text = new StringBuilder();

        try (Workbook workbook = WorkbookFactory.create(new ByteArrayInputStream(content))) {
            for (int i = 0; i < workbook.getNumberOfSheets(); i++) {
                Sheet sheet = workbook.getSheetAt(i);
                text.append("\n--- Sheet: ").append(sheet.getSheetName()).append(" ---\n");

                for (Row row : sheet) {
                    List<String> cells = new ArrayList<>();
                    for (Cell cell : row) {
                        cells.add(getCellValue(cell));
                    }
                    text.append(String.join(" | ", cells)).append("\n");
                }
            }

            Map<String, Object> metadata = new HashMap<>();
            metadata.put("sheets", workbook.getNumberOfSheets());

            return ParseResult.builder()
                    .text(text.toString().trim())
                    .title(filename)
                    .metadata(metadata)
                    .errors(Collections.emptyList())
                    .build();

        } catch (IOException e) {
            throw new BusinessException("Excel 解析失败", e);
        }
    }

    private String getCellValue(Cell cell) {
        if (cell == null) return "";
        return switch (cell.getCellType()) {
            case STRING -> cell.getStringCellValue();
            case NUMERIC -> String.valueOf(cell.getNumericCellValue());
            case BOOLEAN -> String.valueOf(cell.getBooleanCellValue());
            case FORMULA -> cell.getCellFormula();
            default -> "";
        };
    }
}
