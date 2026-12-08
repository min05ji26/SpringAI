package com.example.demo.service;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.client.advisor.SimpleLoggerAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.chat.memory.repository.jdbc.JdbcChatMemoryRepository;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class KioskService {
    private ChatClient chatClient;
    private ChatMemory chatMemory;

    public KioskService(
            JdbcChatMemoryRepository jdbcChatMemoryRepository,
            ChatClient.Builder chatClientBuilder){
        chatMemory = MessageWindowChatMemory.builder()
                .chatMemoryRepository(jdbcChatMemoryRepository)
                .maxMessages(20)
                .build();

        this.chatClient = chatClientBuilder
                .defaultAdvisors(
                        MessageChatMemoryAdvisor.builder(chatMemory).build(),
                        new SimpleLoggerAdvisor(Ordered.LOWEST_PRECEDENCE-1)
                ).build();
    }

    public void start(String id, String info){
        chatMemory.add(id, List.of(
                new UserMessage("[매장 안내]" + info),
                new AssistantMessage("안내 확인했어요!")
        ));
    }

    public String chat(String question, String id){
        return chatClient.prompt().user(question)
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, id))
                .call().content();
    }

    public void finish(String id){
        chatMemory.clear(id);
    }
}
