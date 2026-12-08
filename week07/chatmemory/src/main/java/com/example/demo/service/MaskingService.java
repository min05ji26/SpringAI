package com.example.demo.service;

import com.example.demo.advisor.MaskingAdvisor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Service;

@Service
public class MaskingService {
    ChatClient chatClient;

    public MaskingService(ChatClient.Builder chatClientBuilder){
        this.chatClient = chatClientBuilder
                .defaultAdvisors(new MaskingAdvisor(Ordered.HIGHEST_PRECEDENCE))
                .build();
    }

    public String masking(String question){
        return chatClient.prompt().user(question).call().content();
    }
}
