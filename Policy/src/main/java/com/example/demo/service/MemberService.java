package com.example.demo.service;

import com.example.demo.DTO.Member;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class MemberService {
    @Autowired
    private JdbcTemplate jdbcTemplate;

    private BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    public String signUp(String id, String password, int age, String gender, int income, boolean disabled){
        if(id == null || id.isBlank() || password == null || password.length() < 4){
            return "아이디와 4자 이상 비밀번호를 입력해주세요.";
        }

        //같은 아이디가 있는지 확인
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM member WHERE id = ?", Integer.class, id);
        if(count != null && count > 0){
            return "이미 사용 중인 아이디입니다.";
        }

        jdbcTemplate.update(
                """
                INSERT INTO member (id, password, age, gender, income, disabled)
                VALUES (?,?,?,?,?,?)
                """, id, encoder.encode(password), age, gender, income, disabled);
        return id + "님, 회원가입 완료되었습니다.";
    }

    //로그인 성공
    public Member login(String id, String password){
        var list = jdbcTemplate.queryForList("SELECT * FROM member WHERE id = ?", id);
        if(list.isEmpty() || !encoder.matches(password, (String) list.get(0).get("password"))){
            return null;
        }
        return toMember(list.get(0));
    }

    //세션에 저장된 아이디로 회원 정보 다시 가져오기 (새로고침해도 입력칸 채우려고)
    public Member find(String id){
        var list = jdbcTemplate.queryForList("SELECT * FROM member WHERE id = ?", id);
        return list.isEmpty() ? null : toMember(list.get(0));
    }

    private Member toMember(Map<String, Object> row){
        return new Member(
                (String) row.get("id"),
                (Integer) row.get("age"),
                (String) row.get("gender"),
                (Integer) row.get("income"),
                (Boolean) row.get("disabled"));
    }
}
