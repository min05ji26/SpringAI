package com.example.demo.controller;

import com.example.demo.service.AiService2;
import com.example.demo.service.AiService3;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AiController3 {

    @Autowired
    AiService3 service;

    @PostMapping("/ai/chat3")
    public String chat(String question, String memberId){
        return service.chat(question, memberId);
    }
}
