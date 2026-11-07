package com.example.demo.service;

import com.example.demo.dto.FaceEmbedApiResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.WebClient;

import java.io.IOException;
import java.util.Arrays;

@Service
public class FaceAuthService {
    @Autowired
    private JdbcTemplate jdbcTemplate;

    private WebClient webClient;

    public FaceAuthService(WebClient.Builder webClientBuilder) {
        this.webClient = webClientBuilder.build();
    }

    public float[] getFaceVector(MultipartFile mf) throws IOException {
        MultipartBodyBuilder builder = new MultipartBodyBuilder();
        builder.part("file", mf.getBytes())
                .filename(mf.getOriginalFilename())
                .contentType(MediaType.valueOf(mf.getContentType()));
        return webClient.post()
                .uri("http://localhost:50001/get-face-vector")
                .body(BodyInserters.fromMultipartData(builder.build()))
                .retrieve()
                .bodyToMono(FaceEmbedApiResponse.class)
                .block().vector();
    }

    public String signUp(String name, MultipartFile mf) throws IOException {
        float[] vector = getFaceVector(mf);

        String v = Arrays.toString(vector).replace(" ", "");
        String q = """
                    SELECT (embedding <=> ?::vector) AS distance 
                    FROM face_vector_store 
                    ORDER BY embedding <=> ? ::vector LIMIT 1         
                    """;
        var list = jdbcTemplate.queryForList(q,v,v);

        if (!list.isEmpty() && (Double) list.get(0).get("distance") < 0.6) {
            return "이미 가입 된 얼굴입니다.";
        }

        jdbcTemplate.update(
                """
                INSERT INTO face_vector_store (content, embedding)
                VALUES (?,?::vector)
                """, name, v);
        return name + "님, 회원가입 완료되었습니다.";
    }

    public String login(MultipartFile mf) throws IOException{
        String v = Arrays.toString(getFaceVector(mf)).replace(" ","");
        String q = """
                SELECT content, (embedding<=>?::vector) AS distance
                FROM face_vector_store
                ORDER BY (embedding<=>?::vector)
                LIMIT 1
                """;
        var list = jdbcTemplate.queryForList(q, v, v);
        if (list.isEmpty() || (Double) list.get(0).get("distance") > 0.6) {
            return "등록되지 않은 사용자입니다.";
        }
        return "환영합니다." + list.get(0).get("content") + " 님!";

    }
}


