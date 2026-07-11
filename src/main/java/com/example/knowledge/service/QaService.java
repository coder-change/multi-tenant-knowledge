package com.example.knowledge.service;

import com.example.knowledge.dto.ChatMessageDTO;
import com.example.knowledge.dto.QaRequest;
import com.example.knowledge.dto.QaResponse;
import com.example.knowledge.entity.Conversation;
import com.example.knowledge.tenant.TenantContext;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

/**
 * 同步问答服务（第四阶段版本）。
 *
 * 相较于第二阶段的直连 VectorSearch + LLM，本版本走完整的 ChatOrchestrator 编排链路：
 *   PII 脱敏 → Prompt Guard → 问题改写 → 混合检索 → Rerank → 上下文压缩 →
 *   LLM 调用 → Response Guard → 答案校验 → 引用对齐。
 *
 * 同时负责：
 *   - 会话的获取/创建与历史加载（多轮上下文）
 *   - 用户问题 / AI 回答的持久化
 *   - 用量记录与计费
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class QaService {

    private final ChatOrchestrator chatOrchestrator;
    private final ConversationService conversationService;
    private final QuotaService quotaService;
    private final UsageLogService usageLogService;
    private final BillingService billingService;

    public QaResponse ask(QaRequest request, HttpServletRequest httpRequest) {
        long startTime = System.currentTimeMillis();
        String tenantId = TenantContext.getTenantId();
        Long userId = TenantContext.getUserId();
        String username = TenantContext.getUsername();
        String question = request.getQuestion();

        // 0. 月度问答配额校验
        quotaService.checkMonthlyQuestionQuota(tenantId);

        // 1. 获取或创建会话
        Conversation conversation = getOrCreateConversation(request, tenantId, userId, username, httpRequest);
        Long conversationId = conversation.getId();

        // 2. 加载历史消息（多轮上下文）
        List<ChatMessageDTO> history = conversationService.loadHistoryMessages(conversationId);

        // 3. 走 Orchestrator 执行完整 RAG 链路
        ChatOrchestrator.OrchestratorResult result = chatOrchestrator.execute(request, tenantId, history);

        // 4. 保存用户问题
        conversationService.saveUserMessage(conversationId, tenantId, userId, question, result.sanitizedQuestion());

        // 5. 保存 AI 回答
        conversationService.saveAssistantMessage(conversationId, tenantId, userId,
                result.qaResponse().getAnswer(), result);

        // 6. 记录用量 + 计费
        BigDecimal cost = billingService.calculateAskCost(tenantId, result.totalTokens());
        usageLogService.recordAsk(tenantId, userId, result.totalTokens(), cost);

        long latency = System.currentTimeMillis() - startTime;
        log.info("问答完成: conversationId={}, latency={}ms, tokens={}",
                conversationId, latency, result.totalTokens());

        return result.qaResponse();
    }

    private Conversation getOrCreateConversation(QaRequest request, String tenantId,
                                                  Long userId, String username,
                                                  HttpServletRequest httpRequest) {
        // sessionId 非空 → 复用已有会话
        if (request.getSessionId() != null && !request.getSessionId().isBlank()) {
            try {
                Long convId = Long.parseLong(request.getSessionId());
                var vo = conversationService.getConversationWithMessages(convId, tenantId, userId);
                if (vo != null) {
                    Conversation conv = new Conversation();
                    conv.setId(convId);
                    conv.setTenantId(tenantId);
                    conv.setUserId(userId);
                    return conv;
                }
            } catch (NumberFormatException e) {
                log.warn("无效的 sessionId: {}", request.getSessionId());
            }
        }

        // 否则创建新会话，标题取问题前 30 字
        String ip = httpRequest != null ? httpRequest.getRemoteAddr() : null;
        String ua = httpRequest != null ? httpRequest.getHeader("User-Agent") : null;
        String title = truncateTitle(request.getQuestion());
        return conversationService.createConversation(tenantId, userId, username, title, ip, ua);
    }

    private String truncateTitle(String text) {
        if (text == null) return "新会话";
        String clean = text.replaceAll("\\s+", " ").trim();
        return clean.length() > 30 ? clean.substring(0, 30) + "..." : clean;
    }
}
