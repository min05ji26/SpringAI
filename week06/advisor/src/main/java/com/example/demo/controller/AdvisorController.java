package com.example.demo.controller;

import com.example.demo.service.AdvisorService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/ai")
public class AdvisorController {
    @Autowired
    private AdvisorService service;

    @PostMapping("/advisor-chain1")
    public String advisorChain1(String question){
        return service.advisorChain1(question);
    }
}
