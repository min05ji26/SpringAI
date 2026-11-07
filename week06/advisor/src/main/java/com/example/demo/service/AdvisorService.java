package com.example.demo.service;

import com.example.demo.advisor.AdvisorA;
import com.example.demo.advisor.AdvisorB;
import com.example.demo.advisor.AdvisorC;
import com.example.demo.advisor.MaxCharLengthAdvisor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.SafeGuardAdvisor;
import org.springframework.ai.chat.client.advisor.SimpleLoggerAdvisor;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AdvisorService {
    private ChatClient chatClient;

    public AdvisorService(ChatClient.Builder chatClientbuilder){
        this.chatClient = chatClientbuilder
                .defaultAdvisors(
                        new SafeGuardAdvisor(
                                List.of("욕설","계좌번호","폭탄","폭력","마약"),
                                "해당 질문은 민감한 콘텐츠 요청이므로 응답할 수 없습니다.",
                                Ordered.HIGHEST_PRECEDENCE),
                        new MaxCharLengthAdvisor(Ordered.HIGHEST_PRECEDENCE+1),
                        new SimpleLoggerAdvisor(Ordered.LOWEST_PRECEDENCE-1)
                )
                .build();
    }

    public String advisorChain1(String question){
        return chatClient.prompt()
                .advisors(a -> a.param("maxCharLength",100))
                .user(question)
                .call()
                .content();
    }
}
