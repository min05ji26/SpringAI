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

//추천에 관한 요청을 받는 곳 (실제 일은 AiService)
//  /add     ① 정책 넣기 (ETL)
//  /search  ② 후보 찾기 (벡터 검색만, AI 호출 없음)
//  /reco    ③ 맞춤 추천 (후보 안에서 AI가 1개 선택)
//  /history ⑦ 지난 추천 기록
@RestController
@RequestMapping("/policy")
public class AiController {

    @Autowired
    private AiService aiService;

    //정책 자료를 벡터 DB에 넣기. 두 번 부르면 같은 자료가 또 들어가니 처음 한 번만!
    @PostMapping("/add")
    public void addDocument(){
        aiService.addDocument();
    }

    //벡터 검색 결과만 보기 (LLM 없이). Hit 객체로 담아서 돌려줌
    //화면 아래 '벡터 검색으로 찾은 후보' 목록과 유사도 막대에 쓰임 (/reco 와 같은 조건으로 따로 부름)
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

    //벡터 검색 + LLM 추천
    //[11주차] 대화 기억 ID 정하기
    //  - 로그인했으면 회원 아이디 (AiController2 방식 : 사람마다 기억, 다음에 로그인해도 이어짐)
    //  - 로그인 안 했으면 세션 ID (AiController 방식 : 브라우저를 닫으면 기억 끝)
    //아이디는 화면에서 받지 않고 로그인할 때 세션에 저장한 값만 씀 → 남의 아이디로 기억을 볼 수 없음
    @PostMapping("/reco")
    public String policyCheck(int age, String gender, int income, String want, boolean disabled, HttpSession session){
        String id = session.getId();
        if(session.getAttribute("loginUser") != null){
            id = (String) session.getAttribute("loginUser");
        }
        return aiService.policyCheck(age, gender, income, want, disabled, id);
    }

    //지난 추천 기록 — 추천할 때와 같은 방법으로 대화 기억 ID를 정해서 꺼냄
    @GetMapping("/history")
    public List<History> history(HttpSession session){
        String id = session.getId();
        if(session.getAttribute("loginUser") != null){
            id = (String) session.getAttribute("loginUser");
        }
        return aiService.history(id);
    }
}
