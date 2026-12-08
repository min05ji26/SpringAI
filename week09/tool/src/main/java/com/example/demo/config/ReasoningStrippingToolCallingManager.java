package com.example.demo.config;


import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.model.tool.ToolExecutionResult;
import org.springframework.ai.tool.definition.ToolDefinition;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ReasoningStrippingToolCallingManager implements ToolCallingManager {
    private final ToolCallingManager delegate;
    public ReasoningStrippingToolCallingManager(ToolCallingManager delegate) { this.delegate = delegate; }

    @Override
    public List<ToolDefinition> resolveToolDefinitions(ToolCallingChatOptions options) {
        return delegate.resolveToolDefinitions(options);
    }

    @Override
    public ToolExecutionResult executeToolCalls(Prompt prompt, ChatResponse response) {
        ToolExecutionResult result = delegate.executeToolCalls(prompt, response);
        List<Message> cleaned = result.conversationHistory().stream()
                .map(this::strip).toList();
        return ToolExecutionResult.builder()
                .conversationHistory(cleaned)
                .build();
    }

    private Message strip(Message m) {
        if (m instanceof AssistantMessage am && am.getMetadata().containsKey("reasoningContent")) {
            am.getMetadata().remove("reasoningContent");   // 메타데이터에서 이 키만 제거
        }
        return m;   // 같은 객체 반환 — toolCalls·content 그대로
    }
}