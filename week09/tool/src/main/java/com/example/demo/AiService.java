package com.example.demo;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class AiService {
    @Autowired
    DateTimeTools timeTools;

    ChatClient chatClient;

    public AiService(ChatClient.Builder chatClientBuilder){
        this.chatClient = chatClientBuilder.build();
    }

    public String chat(String q){
        return chatClient.prompt()
                .user(q)
                .tools(timeTools)
                .call().content();
    }
}
