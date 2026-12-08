package com.example.demo.controller;

import com.example.demo.service.AiService;
import com.example.demo.service.AiService2;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AiController2 {

    @Autowired
    AiService2 service;

    @PostMapping("/ai/chat2")
    public String chat(String question, String userId){
        return service.chat(question, userId);
    }
}
