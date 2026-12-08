package com.example.demo.controller;

import com.example.demo.service.MaskingService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class MaskingController {
    @Autowired
    MaskingService maskingService;

    @PostMapping("/ai/masking")
    public String masking(String question){
        return maskingService.masking(question);
    }
}
