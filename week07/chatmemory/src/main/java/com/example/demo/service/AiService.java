package com.example.demo.service;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.client.advisor.SimpleLoggerAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Service;

@Service
public class AiService {
    private ChatClient chatClient;

    public AiService(
            ChatMemory chatMemory,
            ChatClient.Builder chatClientBuilder){
        this.chatClient = chatClientBuilder
                .defaultAdvisors(
                     //   MessageChatMemoryAdvisor.builder(chatMemory).build(),
                        new SimpleLoggerAdvisor(Ordered.LOWEST_PRECEDENCE-1)
                ).build();
    }

    public String chat(String question, String id){
        return chatClient.prompt().user(question)
               // .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, id))
                .call().content();
    }
}
