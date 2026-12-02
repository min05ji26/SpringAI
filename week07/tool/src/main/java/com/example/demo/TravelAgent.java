package com.example.demo;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class TravelAgent {
    private ChatClient chatClient;

    public TravelAgent(ChatClient.Builder chatClientBuilder){
        this.chatClient = chatClientBuilder
                .defaultSystem("""
                        당신은 여행 추천 에이전트 입니다.
                        여행지와 숙박 등급을 정해 장소를 추천하세요.
                        숙박은 '호텔'부터 시작하고, checkBudget(숙박등급)으로 예산을 확인하세요.
                        - 'OVER'이면 : 등급을 변경하여 다시 checkBudget 하세요.
                        - 여러 번 시도해도 'OVER' 이면 : '이 예산으로는 어렵습니다.' 라고 솔직히 답하고
                                        최소 조건의 최소 예산 금액만 알려주세요. 다른 설명은 하지 마세요.
                        - 'OK' 이면 : 그 숙박으로 추천 장소, 일정을 제시하세요
                        """)
                .build();
    }

    Map<String, Integer> stay = Map.of("게스트하우스",3,"모텔",5,"호텔",10);

    int DAILY = 5;  //1일 식비, 교통비 가정

    int nights, budget;

    public String plan(String place, int nights, int budget){
        this.nights = nights;
        this.budget = budget;
        return chatClient.prompt()
                .user("%s %d 박 여행을 추천해줘. 예산은 %d 만원이야.".formatted(place, nights,budget))
                .tools(this)
                .call()
                .content();
    }

    @Tool(description = "숙박 등급으로 실제 여행 경비를 계산해 예산과 비교한다. 결과(OVER/OK)와 실제 경비를 돌려준다.")
    public String checkBudget(@ToolParam(description = "숙박 등급")String lodging){
        int cost = nights * (stay.getOrDefault(lodging, 6)+DAILY);
        String r = cost > budget ? "OVER" : "OK";
        String msg = "[판단] %s -> 실제경비 %d 만원 vs 예산 %d 만원 -> %s".formatted(lodging, cost, budget, r);
        System.out.println(msg);
        return msg;
    }

}
