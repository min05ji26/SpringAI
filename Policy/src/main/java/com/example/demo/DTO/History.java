package com.example.demo.DTO;

import java.util.List;

//지난 추천 기록 한 건 (대화 기억에 저장된 그때의 질문과 답을 그대로 꺼낸 것)
//  want       : 그때 원했던 도움
//  info       : 그때 입력한 사용자 정보 (나이·성별·소득·장애·원하는 것)
//  policyName, type, reason : 그때 AI가 추천한 정책과 이유
//  candidates : 그때 벡터 검색으로 찾았던 후보 정책들
public record History(String want, String info, String policyName, String type, String reason,
                      List<Candidate> candidates) {

    public record Candidate(String name, String type, String text) {
    }
}
