package com.example.demo.service;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.client.advisor.SimpleLoggerAdvisor;
import org.springframework.ai.chat.client.advisor.vectorstore.VectorStoreChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.chat.memory.repository.cassandra.CassandraChatMemoryRepository;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.pgvector.PgVectorStore;
import org.springframework.core.Ordered;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class AiService4 {
    private ChatClient chatClient;

    public AiService4(
            CassandraChatMemoryRepository cassandraChatMemoryRepository,
            ChatClient.Builder chatClientBuilder){

        ChatMemory chatMemory = MessageWindowChatMemory.builder()
                .chatMemoryRepository(cassandraChatMemoryRepository)
                .maxMessages(30)
                .build();


        this.chatClient = chatClientBuilder
                .defaultAdvisors(
                        MessageChatMemoryAdvisor.builder(chatMemory).build(),
                        new SimpleLoggerAdvisor(Ordered.LOWEST_PRECEDENCE-1)
                ).build();
    }

    public String chat(String question, String userId){
        return chatClient.prompt().user(question)
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, userId))
                .call().content();
    }
}
