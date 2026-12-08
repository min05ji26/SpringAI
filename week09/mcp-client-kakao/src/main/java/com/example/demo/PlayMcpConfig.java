package com.example.demo;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;

@Configuration
public class PlayMcpConfig {

    @Bean
    WebClient.Builder webClientBuilder(PlayMcpAuthFilter f){
        return WebClient.builder().filter(f);
    }
}
