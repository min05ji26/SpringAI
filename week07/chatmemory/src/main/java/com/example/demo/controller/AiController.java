package com.example.demo.controller;

import com.example.demo.service.AiService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AiController {

    @Autowired
    AiService service;

    @PostMapping("/ai/chat")
    public String chat(String question, HttpSession session){
        return service.chat(question, session.getId());
    }
}
