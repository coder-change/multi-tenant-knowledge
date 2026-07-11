package com.example.knowledge.service;

import com.example.knowledge.dto.ChatMessageDTO;
import com.example.knowledge.dto.QaRequest;
import com.example.knowledge.dto.RetrievedChunk;
import com.example.knowledge.dto.SseChatRequest;
import com.example.knowledge.entity.Conversation;
import com.example.knowledge.service.retrieval.AnswerCitationService;
import com.example.knowledge.tenant.TenantContext;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import reactor.core.publisher.Flux;
import reactor.core.scheduler.Schedulers;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class SseChatService {
    
    private final ChatOrchestrator chatOrchestrator;
    private final ConversationService conversationService;
    private final QuotaService quotaService;
    private final UsageLogService usageLogService;
    private final PromptTemplateService promptTemplateService;
    private final ChatClient chatClient;
    private final AnswerCitationService answerCitationService;
    
    /** 共享线程池，避免每次请求创建新线程造成泄漏 */
    private static final ExecutorService SSE_EXECUTOR = Executors.newCachedThreadPool(r -> {
        Thread t = new Thread(r, "sse-worker");
        t.setDaemon(true);
        return t;
    });
    
    public SseEmitter streamAsk(SseChatRequest request, HttpServletRequest httpRequest) {
        SseEmitter emitter = new SseEmitter(120_000L);
        String tenantId = TenantContext.getTenantId();
        Long userId = TenantContext.getUserId();
        String username = TenantContext.getUsername();
        String question = request.getQuestion();
        
        log.info("开始流式问答: question={}, tenant={}", question, tenantId);
        
        // 配额校验
        try {
            quotaService.checkMonthlyQuestionQuota(tenantId);
        } catch (Exception e) {
            sendEvent(emitter, "error", "[配额超限：" + e.getMessage() + "]");
            emitter.complete();
            return emitter;
        }
        
        // 获取或创建会话
        Conversation conversation = getOrCreateConversation(request, tenantId, userId, username, httpRequest);
        if (conversation == null) {
            sendEvent(emitter, "error", "[会话创建失败]");
            emitter.complete();
            return emitter;
        }
        Long conversationId = conversation.getId();
        List<ChatMessageDTO> history = conversationService.loadHistoryMessages(conversationId);
        
        // 前处理（PII、改写、检索）
        QaRequest qaRequest = new QaRequest();
        qaRequest.setQuestion(question);
        qaRequest.setSessionId(request.getSessionId());
        
        ChatOrchestrator.RetrievalContext ctx;
        try {
            ctx = chatOrchestrator.retrieveContext(qaRequest, tenantId, history);
        } catch (Exception e) {
            log.error("检索上下文失败: {}", e.getMessage(), e);
            sendEvent(emitter, "error", "[检索失败，请重试]");
            emitter.complete();
            return emitter;
        }
        
        if (ctx.guardResult() != null && !ctx.guardResult().allowed()) {
            sendEvent(emitter, "error", "[安全提示：" + ctx.guardResult().message() + "]");
            emitter.complete();
            return emitter;
        }
        
        String rewrittenQuestion = ctx.rewrittenQuestion();
        String context = ctx.context();
        List<RetrievedChunk> chunks = ctx.chunks();
        
        // 保存用户问题
        conversationService.saveUserMessage(conversationId, tenantId, userId, question, ctx.sanitizedQuestion());
        log.info("用户消息已保存, conversationId={}", conversationId);
        
        // 发送 start 事件（含 conversationId，前端用于 URL 同步）
        sendEvent(emitter, "start", jsonPair("conversationId", conversationId));
        // 发送 sources 事件
        sendEvent(emitter, "sources", toSourcesJson(chunks));
        
        // 构造 Prompt
        String systemPrompt = promptTemplateService.getSystemPrompt();
        String userPrompt = promptTemplateService.renderUserPrompt(
                java.util.Map.of("context", context, "question", rewrittenQuestion)
        );
        
        log.info("开始调用 LLM 流式, question={}", rewrittenQuestion);
        
        // 流式调用 LLM
        Flux<String> flux = chatClient.prompt()
                                    .system(systemPrompt)
                                    .user(userPrompt)
                                    .stream()
                                    .content();
        
        StringBuilder answerBuffer = new StringBuilder();
        
        flux.publishOn(Schedulers.fromExecutor(SSE_EXECUTOR))
                .doOnSubscribe(s -> log.info("LLM 流式订阅已建立，等待首 token..."))
                .doOnNext(chunk -> {
                    answerBuffer.append(chunk);
                    sendEvent(emitter, "delta", jsonPair("content", chunk));
                })
                .doOnComplete(() -> {
                    String finalAnswer = answerBuffer.toString();
                    log.info("LLM 流式完成, totalChars={}", finalAnswer.length());
                    
                    // 引用对齐
                    finalAnswer = answerCitationService.alignCitations(finalAnswer, chunks);
                    
                    // 保存助手消息
                    ChatOrchestrator.OrchestratorResult mockResult = new ChatOrchestrator.OrchestratorResult(
                            null, 0, 0, "deepseek-v4-pro",
                            promptTemplateService.getCurrentVersion(),
                            chunks.stream().map(RetrievedChunk::getChunkId).collect(Collectors.toList()),
                            ctx.sanitizedQuestion()
                    );
                    conversationService.saveAssistantMessage(conversationId, tenantId, userId, finalAnswer, mockResult);
                    
                    // 用量记录
                    usageLogService.recordAsk(tenantId, userId, 0, java.math.BigDecimal.ZERO);
                    
                    // 发送 done 事件
                    sendEvent(emitter, "done",
                            jsonPair("latencyMs", System.currentTimeMillis()) + "," +
                                    jsonPair("totalTokens", 0));
                    emitter.complete();
                    log.info("SSE 流式完成, conversationId={}", conversationId);
                })
                .doOnError(e -> {
                    log.error("LLM 流式异常: {}", e.getMessage(), e);
                    sendEvent(emitter, "error", jsonPair("message", e.getMessage() != null ? e.getMessage() : "未知错误"));
                    emitter.completeWithError(e);
                })
                .subscribe();
        
        return emitter;
    }
    
    // ============ SSE 辅助 ============
    
    /**
     * 发送 JSON 格式的 SSE 事件，与前端的 SseEvent 类型对齐。
     * 格式: data: {"type":"delta","content":"xxx"}\n\n
     */
    private void sendEvent(SseEmitter emitter, String type, String jsonFields) {
        try {
            String json = "{\"type\":\"" + type + "\"" + (jsonFields.isEmpty() ? "" : "," + jsonFields) + "}";
            emitter.send(SseEmitter.event().data(json));
        } catch (IOException e) {
            log.warn("SSE 发送失败 type={}: {}", type, e.getMessage());
            // 不要 completeWithError，让 doOnError 统一处理
        }
    }
    
    /** 辅助：生成 "key":"escapedValue" JSON 片段 */
    private String jsonPair(String key, Object value) {
        String val = value == null ? "" : String.valueOf(value).replace("\\", "\\\\").replace("\"", "\\\"");
        return "\"" + key + "\":\"" + val + "\"";
    }
    
    /** 辅助：生成 sources JSON 片段 */
    private String toSourcesJson(List<RetrievedChunk> chunks) {
        StringBuilder sb = new StringBuilder("\"sources\":[");
        for (int i = 0; i < chunks.size(); i++) {
            if (i > 0) sb.append(",");
            RetrievedChunk c = chunks.get(i);
            sb.append("{")
                    .append(jsonPair("chunkId", c.getChunkId())).append(",")
                    .append(jsonPair("documentId", c.getDocumentId())).append(",")
                    .append(jsonPair("documentTitle", c.getDocumentTitle())).append(",")
                    .append(jsonPair("content", c.getContent())).append(",")
                    .append("\"score\":").append(c.getScore()).append(",");
            if (c.getRerankScore() > 0f) {
                sb.append("\"rerankScore\":").append(c.getRerankScore()).append(",");
            }
            sb.append("\"chunkIndex\":").append(c.getChunkIndex());
            sb.append("}");
        }
        sb.append("]");
        return sb.toString();
    }
    
    // ============ 会话辅助 ============
    
    private Conversation getOrCreateConversation(SseChatRequest request, String tenantId,
                                                 Long userId, String username,
                                                 HttpServletRequest httpRequest) {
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