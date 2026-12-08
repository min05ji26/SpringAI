package com.example.demo.service;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.SimpleLoggerAdvisor;
import org.springframework.ai.chat.client.advisor.vectorstore.QuestionAnswerAdvisor;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.document.Document;
import org.springframework.ai.document.DocumentReader;
import org.springframework.ai.rag.advisor.RetrievalAugmentationAdvisor;
import org.springframework.ai.rag.preretrieval.query.expansion.MultiQueryExpander;
import org.springframework.ai.rag.preretrieval.query.transformation.RewriteQueryTransformer;
import org.springframework.ai.rag.preretrieval.query.transformation.TranslationQueryTransformer;
import org.springframework.ai.rag.retrieval.search.VectorStoreDocumentRetriever;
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
public class RagService2 {
    @Autowired
    private VectorStore vectorStore;
    private ChatClient chatClient;
    @Autowired
    private ChatModel chatModel;

    public RagService2(ChatClient.Builder chatClientBuilder){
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
        RewriteQueryTransformer rewriteQueryTransformer = RewriteQueryTransformer.builder()
                .chatClientBuilder(ChatClient.builder(chatModel).defaultAdvisors(new SimpleLoggerAdvisor()))
                .build();

        TranslationQueryTransformer translationQueryTransformer = TranslationQueryTransformer.builder()
                .chatClientBuilder(ChatClient.builder(chatModel).defaultAdvisors(new SimpleLoggerAdvisor()))
                .targetLanguage("korean")
                .build();

        MultiQueryExpander multiQueryExpander = MultiQueryExpander.builder()
                .chatClientBuilder(ChatClient.builder(chatModel).defaultAdvisors(new SimpleLoggerAdvisor()))
                .includeOriginal(true)
                .numberOfQueries(3)
                .build();

        VectorStoreDocumentRetriever vectorStoreDocumentRetriever = VectorStoreDocumentRetriever.builder()
                .vectorStore(vectorStore)
                .similarityThreshold(0.0)
                .topK(3)
                .build();

        RetrievalAugmentationAdvisor ragAdvisor = RetrievalAugmentationAdvisor.builder()
                .queryTransformers(rewriteQueryTransformer)
                .queryExpander(multiQueryExpander)
                .documentRetriever(vectorStoreDocumentRetriever)
                .build();

        return chatClient.prompt()
                .user(question)
                .advisors(ragAdvisor)
                .call()
                .content();
    }
}
