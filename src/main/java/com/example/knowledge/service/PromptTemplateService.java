package com.example.knowledge.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * Prompt 模板管理服务。
 * <p>
 * 将硬编码的 SYSTEM_PROMPT 抽离为可配置模板，支持版本管理和变量渲染。
 * 未来可扩展为从数据库或配置中心加载模板。
 */
@Slf4j
@Service
public class PromptTemplateService {

    private static final String DEFAULT_SYSTEM_TEMPLATE = """
            你是一位专业的企业知识库助手。请根据提供的参考文档片段回答用户问题。
            规则：
            1. 只使用提供的参考文档，不要编造信息
            2. 如果参考文档中没有答案，请明确告知
            3. 回答要简洁、准确、专业
            4. 可以适当引用文档中的关键信息
            """;

    private static final String USER_TEMPLATE = """
            参考文档：
            {{context}}

            用户问题：{{question}}
            """;

    private static final String REWRITE_TEMPLATE = """
            请根据以下历史对话，将用户的最新问题改写为一个完整、独立的问题（消除指代和省略）。
            如果不需要改写，直接返回原问题。

            历史对话：
            {{history}}

            用户最新问题：{{question}}

            改写后的问题（只返回问题本身，不要解释）：
            """;

    /**
     * 获取默认系统 Prompt。
     */
    public String getSystemPrompt() {
        return DEFAULT_SYSTEM_TEMPLATE;
    }

    /**
     * 渲染用户 Prompt。
     *
     * @param variables 变量映射：context, question
     */
    public String renderUserPrompt(Map<String, String> variables) {
        String result = USER_TEMPLATE;
        for (Map.Entry<String, String> entry : variables.entrySet()) {
            result = result.replace("{{" + entry.getKey() + "}}", entry.getValue());
        }
        return result;
    }

    /**
     * 渲染问题改写 Prompt。
     *
     * @param variables 变量映射：history, question
     */
    public String renderRewritePrompt(Map<String, String> variables) {
        String result = REWRITE_TEMPLATE;
        for (Map.Entry<String, String> entry : variables.entrySet()) {
            result = result.replace("{{" + entry.getKey() + "}}", entry.getValue());
        }
        return result;
    }

    /**
     * 获取当前模板版本号（用于追踪）。
     */
    public String getCurrentVersion() {
        return "v1.0";
    }
}