package com.example.knowledge.entity;

/**
 * 文档处理状态枚举
 */
public enum DocumentStatus {
    UPLOADED("已上传"),
    PROCESSING("处理中"),
    INDEXED("已索引"),
    FAILED("处理失败");

    private final String label;

    DocumentStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /**
     * 根据状态名获取中文说明
     */
    public static String getLabel(String name) {
        try {
            return DocumentStatus.valueOf(name).getLabel();
        } catch (IllegalArgumentException e) {
            return name;
        }
    }
}
