package com.example.demo.controller;

import com.example.demo.service.KioskService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class KioskController {

    @Autowired
    KioskService service;

    @PostMapping("/kiosk/start")
    public String start(String id, String info){
        service.start(id, info);
        return "안내 심기 완료";
    }

    @PostMapping("/kiosk/chat")
    public String chat(String id, String order){
        service.chat(id, order);
        return "안내 심기 완료";
    }

    @PostMapping("/kiosk/finish")
    public String finish(String id){
        service.finish(id);
        return "초기화 완료";
    }
}
