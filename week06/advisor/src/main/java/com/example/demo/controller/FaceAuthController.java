package com.example.demo.controller;

import com.example.demo.service.FaceAuthService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@RestController
@RequestMapping("/ai")
public class FaceAuthController {
    @Autowired
    FaceAuthService faceService;

    @PostMapping("/sign-up")
    public String signup(String name, MultipartFile[] attach) throws IOException {
        for(MultipartFile mf : attach){
            faceService.signUp(name, mf);
        }
        return "등록 되었습니다.";
    }

    @PostMapping("/login")
    public String login(MultipartFile attach) throws IOException {
        return faceService.login(attach);
    }

}
