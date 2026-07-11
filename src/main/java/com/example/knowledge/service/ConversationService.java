package com.example.knowledge.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.knowledge.dto.ChatMessageDTO;
import com.example.knowledge.dto.ConversationVO;
import com.example.knowledge.entity.Conversation;
import com.example.knowledge.entity.ConversationMessage;
import com.example.knowledge.mapper.ConversationMapper;
import com.example.knowledge.mapper.ConversationMessageMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 会话管理服务。
 * <p>
 * 负责 Conversation 生命周期管理：创建、查询、消息追加、列表分页。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ConversationService {

    private final ConversationMapper conversationMapper;
    private final ConversationMessageMapper messageMapper;

    /**
     * 创建新会话。
     */
    @Transactional
    public Conversation createConversation(String tenantId, Long userId, String username,
                                           String title, String ipAddress, String userAgent) {
        Conversation conv = new Conversation();
        conv.setTenantId(tenantId);
        conv.setUserId(userId);
        conv.setUsername(username);
        conv.setTitle(truncateTitle(title));
        conv.setIpAddress(ipAddress);
        conv.setUserAgent(userAgent);
        conv.setStatus("ACTIVE");
        conv.setDeleted(0);
        conversationMapper.insert(conv);
        log.info("创建会话: id={}, tenant={}, user={}", conv.getId(), tenantId, userId);
        return conv;
    }

    /**
     * 保存用户问题消息。
     */
    @Transactional
    public void saveUserMessage(Long conversationId, String tenantId, Long userId,
                                 String content, String sanitizedContent) {
        ConversationMessage msg = new ConversationMessage();
        msg.setConversationId(conversationId);
        msg.setTenantId(tenantId);
        msg.setUserId(userId);
        msg.setRole("user");
        msg.setContent(content);
        msg.setSanitizedContent(sanitizedContent);
        msg.setStatus("SUCCESS");
        messageMapper.insert(msg);
    }

    /**
     * 保存助手回答消息（含完整 trace 信息）。
     */
    @Transactional
    public void saveAssistantMessage(Long conversationId, String tenantId, Long userId,
                                      String content,
                                      ChatOrchestrator.OrchestratorResult result) {
        ConversationMessage msg = new ConversationMessage();
        msg.setConversationId(conversationId);
        msg.setTenantId(tenantId);
        msg.setUserId(userId);
        msg.setRole("assistant");
        msg.setContent(content);
        msg.setModelName(result.modelName());
        msg.setTotalTokens(result.totalTokens());
        msg.setLatencyMs(result.latencyMs());
        msg.setPromptTemplateVersion(result.promptTemplateVersion());

        if (result.retrievedChunkIds() != null && !result.retrievedChunkIds().isEmpty()) {
            String jsonArray = result.retrievedChunkIds().stream()
                    .map(id -> "\"" + id + "\"")
                    .collect(java.util.stream.Collectors.joining(",", "[", "]"));
            msg.setRetrievedChunkIds(jsonArray);
        }

        msg.setStatus("SUCCESS");
        messageMapper.insert(msg);

        // 更新会话标题（首次消息时取问题前 30 字作为标题）
        updateTitleIfNeeded(conversationId, content);
    }

    /**
     * 保存失败消息（用于异常时记录）。
     */
    @Transactional
    public void saveErrorMessage(Long conversationId, String tenantId, Long userId,
                                  String role, String content, String errorMessage) {
        ConversationMessage msg = new ConversationMessage();
        msg.setConversationId(conversationId);
        msg.setTenantId(tenantId);
        msg.setUserId(userId);
        msg.setRole(role);
        msg.setContent(content);
        msg.setStatus("FAILED");
        msg.setErrorMessage(errorMessage);
        messageMapper.insert(msg);
    }

    /**
     * 查询用户的会话列表（分页）。
     */
    public List<ConversationVO> listConversations(String tenantId, Long userId, int limit) {
        LambdaQueryWrapper<Conversation> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Conversation::getTenantId, tenantId)
               .eq(Conversation::getUserId, userId)
               .eq(Conversation::getDeleted, 0)
               .eq(Conversation::getStatus, "ACTIVE")
               .orderByDesc(Conversation::getUpdatedAt)
               .last("LIMIT " + limit);

        List<Conversation> list = conversationMapper.selectList(wrapper);
        return list.stream().map(this::toVO).collect(Collectors.toList());
    }

    /**
     * 查询单个会话及其消息。
     */
    public ConversationVO getConversationWithMessages(Long conversationId,
                                                       String tenantId, Long userId) {
        Conversation conv = conversationMapper.selectById(conversationId);
        if (conv == null || !conv.getTenantId().equals(tenantId)
                || !conv.getUserId().equals(userId)) {
            return null;
        }

        ConversationVO vo = toVO(conv);

        LambdaQueryWrapper<ConversationMessage> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ConversationMessage::getConversationId, conversationId)
               .orderByAsc(ConversationMessage::getCreatedAt);
        List<ConversationMessage> messages = messageMapper.selectList(wrapper);

        List<ConversationVO.MessageVO> messageVOs = messages.stream()
                .map(m -> ConversationVO.MessageVO.builder()
                        .id(m.getId())
                        .role(m.getRole())
                        .content(m.getContent())
                        .modelName(m.getModelName())
                        .totalTokens(m.getTotalTokens())
                        .latencyMs(m.getLatencyMs())
                        .createdAt(m.getCreatedAt())
                        .build())
                .collect(Collectors.toList());

        vo.setMessages(messageVOs);
        return vo;
    }

    /**
     * 加载某会话的历史消息（用于多轮对话上下文）。
     */
    public List<ChatMessageDTO> loadHistoryMessages(Long conversationId) {
        LambdaQueryWrapper<ConversationMessage> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ConversationMessage::getConversationId, conversationId)
               .eq(ConversationMessage::getStatus, "SUCCESS")
               .orderByAsc(ConversationMessage::getCreatedAt)
               .last("LIMIT 20");

        List<ConversationMessage> list = messageMapper.selectList(wrapper);
        List<ChatMessageDTO> result = new ArrayList<>();
        for (ConversationMessage m : list) {
            result.add(ChatMessageDTO.builder()
                    .role(m.getRole())
                    .content(m.getContent())
                    .sanitizedContent(m.getSanitizedContent())
                    .build());
        }
        return result;
    }

    /**
     * 逻辑删除会话。
     */
    @Transactional
    public void deleteConversation(Long conversationId, String tenantId, Long userId) {
        LambdaQueryWrapper<Conversation> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Conversation::getId, conversationId)
               .eq(Conversation::getTenantId, tenantId)
               .eq(Conversation::getUserId, userId);

        Conversation update = new Conversation();
        update.setDeleted(1);
        update.setStatus("DELETED");
        conversationMapper.update(update, wrapper);
        log.info("删除会话: id={}", conversationId);
    }

    private ConversationVO toVO(Conversation conv) {
        return ConversationVO.builder()
                .id(conv.getId())
                .title(conv.getTitle())
                .status(conv.getStatus())
                .createdAt(conv.getCreatedAt())
                .updatedAt(conv.getUpdatedAt())
                .build();
    }

    private void updateTitleIfNeeded(Long conversationId, String content) {
        Conversation conv = conversationMapper.selectById(conversationId);
        if (conv != null && (conv.getTitle() == null || conv.getTitle().isEmpty()
                || "新会话".equals(conv.getTitle()))) {
            String newTitle = truncateTitle(content);
            conv.setTitle(newTitle);
            conversationMapper.updateById(conv);
        }
    }

    private String truncateTitle(String text) {
        if (text == null) return "新会话";
        String clean = text.replaceAll("\\s+", " ").trim();
        return clean.length() > 30 ? clean.substring(0, 30) + "..." : clean;
    }
}