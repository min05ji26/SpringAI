package com.example.demo.config;

import com.example.demo.AiService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AiController {

    @Autowired
    AiService aiService;

    @PostMapping("/ai/chat")
    public String chat(String q){
        return aiService.chat(q);
    }
}
