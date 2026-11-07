package com.example.demo.advisor;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.prompt.Prompt;

public class MaxCharLengthAdvisor implements CallAdvisor {

    int order;

    public MaxCharLengthAdvisor(int order){
        this.order = order;
    }

    @Override
    public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
         Integer maxCharLength = (Integer) request.context().get("maxCharLength");

         if(maxCharLength == null){
             maxCharLength = 1000;
         }
         String limitText = maxCharLength+"자 이내로 답해줘.";
         Prompt updatedPrompt = request.prompt().augmentUserMessage(
                 userMessage -> UserMessage.builder()
                         .text(userMessage.getText()+limitText)
                         .build()
         );
         ChatClientRequest updatedRequest = request.mutate().prompt(updatedPrompt).build();
         return chain.nextCall(updatedRequest);
    }

    @Override
    public String getName() {
        return this.getClass().getSimpleName();
    }

    @Override
    public int getOrder() {
        return this.order;
    }
}
