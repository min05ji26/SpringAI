package com.example.demo.config;

import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ToolCallingConfig {
    @Bean
    ToolCallingManager toolCallingManager() {
        return new ReasoningStrippingToolCallingManager(ToolCallingManager.builder().build());
    }
}
