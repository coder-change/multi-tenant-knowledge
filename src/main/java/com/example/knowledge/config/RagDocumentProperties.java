package com.example.knowledge.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

@ConfigurationProperties(prefix = "rag.document")
public class RagDocumentProperties {

    private int maxSizeMb = 50;

    private List<String> allowedTypes = new ArrayList<>(List.of(
            "pdf", "doc", "docx", "xls", "xlsx", "md", "markdown", "txt"
    ));

    private String storagePath = "./uploads";

    public int getMaxSizeMb() {
        return maxSizeMb;
    }

    public void setMaxSizeMb(int maxSizeMb) {
        this.maxSizeMb = maxSizeMb;
    }

    public List<String> getAllowedTypes() {
        return allowedTypes;
    }

    public void setAllowedTypes(List<String> allowedTypes) {
        this.allowedTypes = allowedTypes;
    }

    public String getStoragePath() {
        return storagePath;
    }

    public void setStoragePath(String storagePath) {
        this.storagePath = storagePath;
    }
}
