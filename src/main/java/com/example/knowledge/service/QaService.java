package com.example.knowledge.service;

import com.example.knowledge.dto.QaRequest;
import com.example.knowledge.dto.QaResponse;
import com.example.knowledge.dto.RetrievedChunk;
import com.example.knowledge.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class QaService {

    private final VectorSearchService vectorSearchService;
    private final ChatClient chatClient;
    private final QuotaService quotaService;
    private final UsageLogService usageLogService;
    private final BillingService billingService;

    private static final String SYSTEM_PROMPT = """
            你是一位专业的企业知识库助手。请根据提供的参考文档片段回答用户问题。
            规则：
            1. 只使用提供的参考文档，不要编造信息
            2. 如果参考文档中没有答案，请明确告知
            3. 回答要简洁、准确、专业
            4. 可以适当引用文档中的关键信息
            """;

    public QaResponse ask(QaRequest request) {
        long startTime = System.currentTimeMillis();
        String tenantId = TenantContext.getTenantId();
        Long userId = TenantContext.getUserId();

        // 0. 月度问答配额校验
        quotaService.checkMonthlyQuestionQuota(tenantId);

        // 1. 向量检索
        List<RetrievedChunk> chunks = vectorSearchService.search(
                request.getQuestion(), tenantId, 5
        );

        // 2. 构建上下文
        String context = buildContext(chunks);

        // 3. 调用 LLM 并取 token 用量
        ChatResponse chatResponse = chatClient.prompt()
                .system(SYSTEM_PROMPT)
                .user(buildUserPrompt(request.getQuestion(), context))
                .call()
                .chatResponse();

        String answer = chatResponse.getResult().getOutput().getText();
        int totalTokens = extractTotalTokens(chatResponse);

        // 4. 记录用量 + 实时成本（计费依据）
        BigDecimal cost = billingService.calculateAskCost(tenantId, totalTokens);
        usageLogService.recordAsk(tenantId, userId, totalTokens, cost);

        long latency = System.currentTimeMillis() - startTime;
        log.info("问答完成: latency={}ms, chunks={}, tokens={}", latency, chunks.size(), totalTokens);

        return QaResponse.builder()
                .answer(answer)
                .sources(chunks)
                .confidence(calculateConfidence(chunks))
                .latencyMs(latency)
                .build();
    }

    private int extractTotalTokens(ChatResponse response) {
        if (response == null || response.getMetadata() == null) {
            return 0;
        }
        Usage usage = response.getMetadata().getUsage();
        if (usage == null || usage.getTotalTokens() == null) {
            return 0;
        }
        return usage.getTotalTokens().intValue();
    }

    private String buildContext(List<RetrievedChunk> chunks) {
        if (chunks.isEmpty()) {
            return "（未找到相关文档）";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < chunks.size(); i++) {
            sb.append("[").append(i + 1).append("] ")
              .append(chunks.get(i).getContent().trim())
              .append("\n\n");
        }
        return sb.toString().trim();
    }

    private String buildUserPrompt(String question, String context) {
        return """
                参考文档：
                %s

                用户问题：%s
                """.formatted(context, question);
    }

    private double calculateConfidence(List<RetrievedChunk> chunks) {
        if (chunks.isEmpty()) return 0.0;
        double avgScore = chunks.stream()
                .mapToDouble(RetrievedChunk::getScore)
                .average()
                .orElse(0);
        return Math.min(1.0, Math.max(0, avgScore));
    }
}
