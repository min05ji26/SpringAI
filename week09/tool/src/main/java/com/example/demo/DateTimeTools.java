package com.example.demo;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
public class DateTimeTools {

    //llm이 참조하는 정보
    @Tool(description = "현재 날짜와 시간 정보를 제공합니다.")
    public String getCurrentDateTime(){
        return LocalDateTime.now().toString();
    }

    @Tool(description = "지정된 시간에 사용자 알람을 설정합니다.")
    public void setAlarm(@ToolParam(description = "ISO-8601 형식의 시간") String time){
        LocalDateTime alarm = LocalDateTime.parse(time);
    }
}
