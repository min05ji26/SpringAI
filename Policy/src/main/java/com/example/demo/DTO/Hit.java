package com.example.demo.DTO;

//검색 결과에서 화면에 보여줄 것만 골라담는 상자
//  name·type : 메타데이터에서 꺼낸 정책 이름·분류
//  text      : 정책 설명 (유사도 검색 대상이었던 본문)
//  score     : 유사도 (1에 가까울수록 '원하는 도움'과 비슷함)
public record Hit(String name, String type, String text, double score) {
}
