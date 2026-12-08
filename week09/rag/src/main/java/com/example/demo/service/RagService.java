package com.example.demo.service;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.SimpleLoggerAdvisor;
import org.springframework.ai.chat.client.advisor.vectorstore.QuestionAnswerAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.document.DocumentReader;
import org.springframework.ai.document.Document;
import org.springframework.ai.reader.TextReader;
import org.springframework.ai.reader.pdf.PagePdfDocumentReader;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.Ordered;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@Service
public class RagService {
    @Autowired
    private VectorStore vectorStore;
    private ChatClient chatClient;

    public RagService(ChatClient.Builder chatClientBuilder){
        this.chatClient = chatClientBuilder
                .defaultAdvisors(new SimpleLoggerAdvisor(Ordered.LOWEST_PRECEDENCE-1)
                ).build();
    }

    public String etl(MultipartFile file) throws IOException {
        //Extract
        Resource resource = new ByteArrayResource(file.getBytes());
        DocumentReader reader = new PagePdfDocumentReader(resource);
        List<Document> documents = reader.read();

        //transform
        List<Document> tDocuments = TokenTextSplitter.builder()
                .withChunkSize(400)
                .build().apply(documents);

        //load
        vectorStore.add(tDocuments);
        return "올린 문서를 추출-변환-적재 완료";
    }


    public String chat(String question){
        QuestionAnswerAdvisor rag = QuestionAnswerAdvisor.builder(vectorStore).build();

        return chatClient.prompt().user(question)
                .advisors(rag)
                .call().content();
    }
}
