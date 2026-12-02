package com.example.demo.service;

import com.example.demo.DTO.Member;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Map;

/*
 * ⑥ 회원가입 / 로그인 [10주차 FaceAuthService 구조 응용]
 *   - JdbcTemplate 으로 SQL을 직접 써서 member 테이블에 저장·조회 (얼굴 벡터 대신 아이디 + 비밀번호)
 *   - 테이블은 schema.sql 이 만듦 (id 가 PRIMARY KEY → DB에서도 같은 아이디가 두 번 못 들어감)
 *   - 로그인한 아이디는 컨트롤러가 세션에 저장 → 대화 기억 이름표(CONVERSATION_ID)로 쓰임
 */
@Service
public class MemberService {
    @Autowired
    private JdbcTemplate jdbcTemplate;

    //비밀번호 암호화 도구 (spring-security-crypto)
    //  encode()  : 저장할 때 암호화 → DB에는 "$2a$10$..." 처럼 원래 비밀번호를 알 수 없는 값만 남음
    //  matches() : 로그인할 때 입력한 비밀번호와 암호화된 값이 맞는지 비교
    private BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    //회원가입   POST /policy/sign-up
    //  제약 ① 아이디 필수, 비밀번호 4자 이상
    //  제약 ② 같은 아이디가 있으면 거절 (+ DB의 PRIMARY KEY로 한 번 더 막힘)
    //  제약 ③ 비밀번호는 암호화해서 저장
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

    //로그인   POST /policy/login
    //  아이디로 찾고 → encoder.matches()로 비밀번호 비교
    //  성공 : 회원 정보(Member), 실패(없는 아이디 또는 틀린 비밀번호) : null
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

    //DB 조회 결과 한 줄(Map : 칸 이름 → 값)을 Member 로 바꿈
    //  Map 값은 Object 라서 원래 타입으로 형변환 (TEXT→String, INT→Integer, BOOLEAN→Boolean)
    //  password 는 일부러 빼서 화면으로 나가지 않게 함
    //  login() 과 find() 두 곳에서 같은 변환을 쓰므로 메서드 하나로 뺌
    private Member toMember(Map<String, Object> row){
        return new Member(
                (String) row.get("id"),
                (Integer) row.get("age"),
                (String) row.get("gender"),
                (Integer) row.get("income"),
                (Boolean) row.get("disabled"));
    }
}
