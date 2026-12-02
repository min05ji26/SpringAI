package com.example.demo.DTO;

//지난 추천 기록 한 줄 : 원하는 것 → 추천받은 정책
public record History(String want, String policyName, String type) {
}
