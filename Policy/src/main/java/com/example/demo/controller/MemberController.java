package com.example.demo.controller;

import com.example.demo.DTO.Member;
import com.example.demo.service.MemberService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

//⑥ 회원가입 / 로그인 / 로그아웃 요청을 받는 곳 (실제 일은 MemberService)
//로그인하면 아이디를 세션("loginUser")에 저장 → AiController가 꺼내서 대화 기억 ID로 씀
//세션(HttpSession) : 브라우저마다 서버에 따로 생기는 저장 공간. 로그인 상태를 기억하는 데 씀
@RestController
@RequestMapping("/policy")
public class MemberController {
    @Autowired
    MemberService memberService;

    @PostMapping("/sign-up")
    public String signUp(String id, String password, int age, String gender, int income, boolean disabled){
        return memberService.signUp(id, password, age, gender, income, disabled);
    }

    //성공하면 회원 정보(JSON), 실패하면 빈 응답
    @PostMapping("/login")
    public Member login(String id, String password, HttpSession session){
        Member member = memberService.login(id, password);
        if(member != null){
            session.setAttribute("loginUser", member.id());
        }
        return member;
    }

    //세션에서 아이디만 지움 → 이후 추천은 세션 ID로 기억 (회원 기억은 DB에 그대로 남아 다음 로그인 때 이어짐)
    @PostMapping("/logout")
    public void logout(HttpSession session){
        session.removeAttribute("loginUser");
    }

    //지금 로그인한 회원 정보 (새로고침해도 로그인 상태 유지용). 로그인 안 했으면 빈 응답
    @GetMapping("/me")
    public Member me(HttpSession session){
        Object id = session.getAttribute("loginUser");
        return id == null ? null : memberService.find((String) id);
    }
}
