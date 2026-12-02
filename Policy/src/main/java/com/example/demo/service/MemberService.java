package com.example.demo.service;

import com.example.demo.DTO.Member;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Map;

//회원가입 / 로그인 — 10주차 FaceAuthService 처럼 JdbcTemplate으로 SQL을 직접 씀
//얼굴 벡터 대신 아이디 + 비밀번호로 사람을 구분
@Service
public class MemberService {
    @Autowired
    private JdbcTemplate jdbcTemplate;

    //비밀번호 암호화 도구. encode() 로 암호화, matches() 로 맞는지 비교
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

    //로그인 성공 : 회원 정보, 실패 : null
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
