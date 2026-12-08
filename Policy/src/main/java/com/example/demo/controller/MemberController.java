package com.example.demo.controller;

import com.example.demo.DTO.Member;
import com.example.demo.service.MemberService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/policy")
public class MemberController {
    @Autowired
    MemberService memberService;

    @PostMapping("/sign-up")
    public String signUp(String id, String password, int age, String gender, int income, boolean disabled){
        return memberService.signUp(id, password, age, gender, income, disabled);
    }

    @PostMapping("/login")
    public Member login(String id, String password, HttpSession session){
        Member member = memberService.login(id, password);
        if(member != null){
            session.setAttribute("loginUser", member.id());
        }
        return member;
    }

    @PostMapping("/logout")
    public void logout(HttpSession session){
        session.removeAttribute("loginUser");
    }

    @GetMapping("/me")
    public Member me(HttpSession session){
        Object id = session.getAttribute("loginUser");
        return id == null ? null : memberService.find((String) id);
    }
}
