package com.example.demo;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class TravelController {
    @Autowired
    TravelAgent travelAgent;

    @PostMapping("/travel/plan")
    public String plan(String place, int nights, int budget){
        return travelAgent.plan(place,nights,budget);
    }
}
