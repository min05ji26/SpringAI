package com.example.demo.controller;

import com.example.demo.service.AiService3;
import com.example.demo.service.AiService4;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AiController4 {

    @Autowired
    AiService4 service;

    @PostMapping("/ai/chat4")
    public String chat(String question, String memberId){
        return service.chat(question, memberId);
    }
}
