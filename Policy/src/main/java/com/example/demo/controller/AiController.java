package com.example.demo.controller;

import com.example.demo.DTO.History;
import com.example.demo.DTO.Hit;
import com.example.demo.service.AiService;
import jakarta.servlet.http.HttpSession;
import org.springframework.ai.document.Document;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping("/policy")
public class AiController {

    @Autowired
    private AiService aiService;

    @PostMapping("/add")
    public void addDocument(){
        aiService.addDocument();
    }

    @PostMapping("/search")
    public List<Hit> searchPolicy(int age, String gender, int income, String want, boolean disabled){
        List<Document> documentlist = aiService.searchPolicy(age, gender, income, want, disabled);
        List<Hit> result = new ArrayList<>();
        for(Document document : documentlist){
            result.add(new Hit((String) document.getMetadata().get("name"), (String) document.getMetadata().get("type"),
                    document.getText(), document.getScore()));
        }
        return result;
    }

    @PostMapping("/reco")
    public String policyCheck(int age, String gender, int income, String want, boolean disabled, HttpSession session){
        String id = session.getId();
        if(session.getAttribute("loginUser") != null){
            id = (String) session.getAttribute("loginUser");
        }
        return aiService.policyCheck(age, gender, income, want, disabled, id);
    }

    @GetMapping("/history")
    public List<History> history(HttpSession session){
        String id = session.getId();
        if(session.getAttribute("loginUser") != null){
            id = (String) session.getAttribute("loginUser");
        }
        return aiService.history(id);
    }
}
