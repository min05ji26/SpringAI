package com.example.demo.config;

import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ReasoningStrippingChatMemory implements ChatMemory {

    private final ChatMemory delegate;

    public ReasoningStrippingChatMemory(ChatMemory delegate) {
        this.delegate = delegate;
    }

    @Override
    public void add(String conversationId, List<Message> messages) {
        List<Message> cleaned = messages.stream().map(this::strip).toList();
        delegate.add(conversationId, cleaned);
    }

    private Message strip(Message message) {
        if (message instanceof AssistantMessage am
                && am.getMetadata().containsKey("reasoningContent")) {
            return new AssistantMessage(am.getText());
        }
        return message;
    }

    @Override
    public List<Message> get(String conversationId) {
        return delegate.get(conversationId);
    }

    @Override
    public void clear(String conversationId) {
        delegate.clear(conversationId);
    }
}
