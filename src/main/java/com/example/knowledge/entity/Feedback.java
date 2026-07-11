package com.example.knowledge.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("feedbacks")
public class Feedback {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String tenantId;
    private Long userId;
    private Long conversationId;
    private Long messageId;
    private Integer rating;      // 1-5 星，或 1=赞 0=踩
    private String comment;      // 文字反馈
    private String tags;         // 逗号分隔标签，如 "不准确,未找到"
    private LocalDateTime createdAt;
}
