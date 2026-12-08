package com.example.demo.advisor;

import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;

import java.util.List;

public class MaskingAdvisor implements CallAdvisor {

    private int order;
    public MaskingAdvisor(int order){
        this.order = order;
    }

    @Override
    public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain){
        ChatClientResponse res = chain.nextCall(request);
        String answer = res.chatResponse().getResult().getOutput().getText();
        String masked = (answer == null ? "" : answer)
                .replaceAll("01\\d[-\u2010-\u2015\u00A0\s]?\\d{3,4}[-\u2010-\u2015\u00A0\s]?\\d{4}", "010-****-****") // 전화
                .replaceAll("\\d{6}[-\u2010-\u2015\u00A0\s]?\\d{7}", "******-*******") // 주민
                .replaceAll("[\\w.]+@[\\w.]+", "***@***"); // 이메일
        ChatResponse r = new ChatResponse(
                List.of(new Generation((new AssistantMessage(masked))))
        );
        return new ChatClientResponse(r, res.context());
    }

    @Override
    public String getName(){
        return this.getClass().getSimpleName();
    }

    @Override
    public int getOrder(){
        return this.order;
    }
}
