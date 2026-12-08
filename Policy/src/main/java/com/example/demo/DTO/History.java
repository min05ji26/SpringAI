package com.example.demo.DTO;

import java.util.List;

public record History(String want, String info, String policyName, String type, String reason,
                      List<Candidate> candidates) {

    public record Candidate(String name, String type, String text) {
    }
}
