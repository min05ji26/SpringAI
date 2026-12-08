package com.example.demo;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.stereotype.Service;

@Service
public class AiService {

    ChatClient chatClient;

    public AiService(ChatClient.Builder chatClientBuilder,
                     ToolCallbackProvider toolCallbackProvider){
        this.chatClient = chatClientBuilder
                .defaultTools(toolCallbackProvider)
                .build();
    }

    public String chat(String q){
        return chatClient.prompt()
                .user(q)
                .call().content();
    }
}
