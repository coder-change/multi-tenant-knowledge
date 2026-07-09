package com.example.knowledge.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("document_chunks")
public class Chunk {

    @TableId
    private String id;

    private String tenantId;
    private String documentId;
    private Integer chunkIndex;

    private String content;
    private Integer startOffset;
    private Integer endOffset;
    private Integer tokenCount;
    private String vectorId;

    private LocalDateTime createdAt;
}
