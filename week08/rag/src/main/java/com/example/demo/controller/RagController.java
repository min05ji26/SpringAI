package com.example.demo.controller;

import com.example.demo.service.AiService;
import com.example.demo.service.RagService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@RestController
public class RagController {

    @Autowired
    RagService service;

    @PostMapping("/rag/etl")
    public String etl(MultipartFile file) throws IOException {
        return service.etl(file);
    }

    @PostMapping("/rag/chat")
    public String chat(String question){
        return service.chat(question);
    }
}
