package com.example.demo.DTO;

//회원 정보 (비밀번호는 화면으로 보내지 않으므로 뺌)
public record Member(String id, int age, String gender, int income, boolean disabled) {
}
