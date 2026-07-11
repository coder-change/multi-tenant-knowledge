package com.example.knowledge.service;

import com.example.knowledge.dto.ChatMessageDTO;
import com.example.knowledge.dto.PiiDetectionResult;
import com.example.knowledge.dto.QaRequest;
import com.example.knowledge.dto.QaResponse;
import com.example.knowledge.dto.RetrievedChunk;
import com.example.knowledge.service.privacy.DesensitizationService;
import com.example.knowledge.service.privacy.PiiDetectionService;
import com.example.knowledge.service.privacy.PromptGuardService;
import com.example.knowledge.service.privacy.ResponseGuardService;
import com.example.knowledge.service.retrieval.AnswerCitationService;
import com.example.knowledge.service.retrieval.HybridSearchService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * LLM 问答编排器。
 * <p>
 * 封装完整问答链路：
 * PromptGuard → PII检测 → 脱敏 → 问题改写 → 向量检索 → 上下文组装 → LLM调用 → ResponseGuard → 答案校验。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ChatOrchestrator {

    private final VectorSearchService vectorSearchService;
    private final HybridSearchService hybridSearchService;
    private final AnswerCitationService answerCitationService;
    private final ChatClient chatClient;
    private final PromptTemplateService promptTemplateService;
    private final PiiDetectionService piiDetectionService;
    private final DesensitizationService desensitizationService;
    private final PromptGuardService promptGuardService;
    private final ResponseGuardService responseGuardService;

    public OrchestratorResult execute(QaRequest request, String tenantId,
                                       List<ChatMessageDTO> historyMsgs) {
        long startTime = System.currentTimeMillis();
        String question = request.getQuestion();

        // 前处理（PII、改写、检索、上下文构建）
        RetrievalContext ctx = retrieveContext(request, tenantId, historyMsgs);
        if (ctx.guardResult() != null && !ctx.guardResult().allowed()) {
            QaResponse blockedResponse = QaResponse.builder()
                    .answer("[安全提示：" + ctx.guardResult().message() + "]")
                    .sources(List.of())
                    .confidence(0.0)
                    .latencyMs(0)
                    .build();
            return new OrchestratorResult(
                    blockedResponse, 0, 0, "blocked", "v1.0", List.of(), question
            );
        }

        String rewrittenQuestion = ctx.rewrittenQuestion();
        String context = ctx.context();
        List<RetrievedChunk> chunks = ctx.chunks();
        String sanitizedQuestion = ctx.sanitizedQuestion();

        // 5. 构造 Prompt
        String systemPrompt = promptTemplateService.getSystemPrompt();
        String userPrompt = promptTemplateService.renderUserPrompt(
                Map.of("context", context, "question", rewrittenQuestion)
        );

        // 6. 调用 LLM
        ChatResponse chatResponse = chatClient.prompt()
                .system(systemPrompt)
                .user(userPrompt)
                .call()
                .chatResponse();

        String answer = chatResponse.getResult().getOutput().getText();
        int totalTokens = extractTotalTokens(chatResponse);
        int latency = (int) (System.currentTimeMillis() - startTime);

        // 7. 回答安全检查
        ResponseGuardService.GuardResult respGuard = responseGuardService.check(answer, tenantId);
        if (!respGuard.allowed()) {
            log.warn("Response Guard 过滤: code={}", respGuard.code());
            answer = responseGuardService.filter(answer, respGuard);
        }

        // 8. 简单答案校验
        String verifiedAnswer = verifyAnswer(answer, chunks);

        // 9. 引用对齐（校验 [1][2] 合法性，无引用则追加来源索引）
        String citedAnswer = answerCitationService.alignCitations(verifiedAnswer, chunks);

        // 10. 组装结果
        List<String> chunkIds = chunks.stream()
                .map(RetrievedChunk::getChunkId)
                .collect(Collectors.toList());

        QaResponse qaResponse = QaResponse.builder()
                .answer(citedAnswer)
                .sources(chunks)
                .confidence(calculateConfidence(chunks))
                .latencyMs(latency)
                .build();

        return new OrchestratorResult(
                qaResponse,
                totalTokens,
                latency,
                "deepseek-v4-pro",
                promptTemplateService.getCurrentVersion(),
                chunkIds,
                sanitizedQuestion
        );
    }

    /**
     * 问题改写：结合历史对话补全上下文。
     * 如果无历史消息或单轮对话，直接返回原问题。
     */
    private String rewriteQuestion(String question, List<ChatMessageDTO> history) {
        if (history == null || history.size() < 2) {
            return question;
        }

        String historyText = history.stream()
                .map(m -> m.getRole() + ": " + m.getContent())
                .collect(Collectors.joining("\n"));

        String rewritePrompt = promptTemplateService.renderRewritePrompt(
                Map.of("history", historyText, "question", question)
        );

        try {
            String rewritten = chatClient.prompt()
                    .user(rewritePrompt)
                    .call()
                    .content();
            return rewritten != null ? rewritten.trim() : question;
        } catch (Exception e) {
            log.warn("问题改写失败，使用原问题: {}", e.getMessage());
            return question;
        }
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

    /**
     * 简单答案校验：如果检索为空但 LLM 给了答案，追加免责声明。
     * 未来可扩展幻觉检测、引用一致性校验等。
     */
    private String verifyAnswer(String answer, List<RetrievedChunk> chunks) {
        if (chunks.isEmpty() && !answer.contains("未找到")) {
            return answer + "\n\n（注：当前未检索到相关文档，以上回答可能基于通用知识，请谨慎参考。）";
        }
        return answer;
    }

    private double calculateConfidence(List<RetrievedChunk> chunks) {
        if (chunks.isEmpty()) return 0.0;
        double avgScore = chunks.stream()
                .mapToDouble(RetrievedChunk::getScore)
                .average()
                .orElse(0);
        return Math.min(1.0, Math.max(0, avgScore));
    }

    /**
     * 仅执行检索和前处理（PII、改写、混合检索、上下文构建），不调用 LLM。
     * 供 SSE 流式服务复用。
     */
    public RetrievalContext retrieveContext(QaRequest request, String tenantId,
                                             List<ChatMessageDTO> historyMsgs) {
        String question = request.getQuestion();

        // 0. Prompt 安全网关检查
        PromptGuardService.GuardResult promptGuard = promptGuardService.check(question);
        if (!promptGuard.allowed()) {
            log.warn("Prompt Guard 拦截: code={}, message={}", promptGuard.code(), promptGuard.message());
            return new RetrievalContext(question, null, List.of(), null, promptGuard);
        }

        // 1. PII 检测与脱敏
        PiiDetectionResult piiResult = piiDetectionService.detect(question);
        String sanitizedQuestion = question;
        if (piiResult.isHasPii()) {
            sanitizedQuestion = desensitizationService.desensitize(
                    question, piiResult, DesensitizationService.Strategy.MASK
            );
            log.info("PII 脱敏: original='{}', sanitized='{}'", question, sanitizedQuestion);
        }

        // 2. 问题改写
        String rewrittenQuestion = rewriteQuestion(sanitizedQuestion, historyMsgs);

        // 3. 混合检索
        List<RetrievedChunk> chunks = hybridSearchService.search(rewrittenQuestion, tenantId);

        // 4. 构建上下文
        String context = buildContext(chunks);

        return new RetrievalContext(sanitizedQuestion, rewrittenQuestion, chunks, context, promptGuard);
    }

    public record RetrievalContext(
            String sanitizedQuestion,
            String rewrittenQuestion,
            List<RetrievedChunk> chunks,
            String context,
            PromptGuardService.GuardResult guardResult
    ) {}

    public record OrchestratorResult(
            QaResponse qaResponse,
            int totalTokens,
            int latencyMs,
            String modelName,
            String promptTemplateVersion,
            List<String> retrievedChunkIds,
            String sanitizedQuestion
    ) {}
}