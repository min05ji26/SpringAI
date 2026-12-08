package com.example.demo.controller;

import com.example.demo.service.RagService;
import com.example.demo.service.RagService2;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@RestController
public class RagController2 {

    @Autowired
    RagService2 service;


    @PostMapping("/rag2/etl")
    public String etl(MultipartFile file) throws IOException {
        return service.etl(file);
    }

    @PostMapping("/rag2/chat")
    public String chat(String question){
        return service.chat(question);
    }
}
