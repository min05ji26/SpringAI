package com.example.demo.service;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.client.advisor.SafeGuardAdvisor;
import org.springframework.ai.chat.client.advisor.vectorstore.VectorStoreChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.chat.memory.repository.jdbc.JdbcChatMemoryRepository;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import com.example.demo.DTO.History;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.chat.prompt.SystemPromptTemplate;
import org.springframework.ai.document.Document;
import org.springframework.ai.document.DocumentReader;
import org.springframework.ai.reader.JsonReader;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.pgvector.PgVectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.Ordered;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class AiService {
    private ChatClient chatClient;
    //대화 기억. 추천할 때 Advisor가 쓰고, '지난 추천 기록'을 보여줄 때도 꺼내 씀 (KioskService 처럼 필드로 둠)
    private ChatMemory chatMemory;

    @Autowired
    private VectorStore vectorStore;

    public AiService(
            JdbcChatMemoryRepository jdbcChatMemoryRepository,
            JdbcTemplate jdbcTemplate,
            EmbeddingModel embeddingModel,
            ChatClient.Builder chatClientbuilder){

        chatMemory = MessageWindowChatMemory.builder()
                .chatMemoryRepository(jdbcChatMemoryRepository)
                .maxMessages(30)
                .build();

        VectorStore chatMemoryVectorStore = PgVectorStore.builder(jdbcTemplate, embeddingModel)
                .initializeSchema(false)
                .schemaName("public")
                //벡터 테이블 이름
                .vectorTableName("policy_memory")
                .dimensions(1024)
                .build();

        this.chatClient = chatClientbuilder
                .defaultAdvisors(
                        new SafeGuardAdvisor(
                                List.of("주민등록번호","계좌번호","카드번호","비밀번호","마약","폭탄","메롱"),
                                """
                                { "policy_name":"요청 거절", "type":"차단", "reason":"해당 질문은 민감한 콘텐츠 요청이므로 응답할 수 없습니다." }
                                """,
                                Ordered.HIGHEST_PRECEDENCE),
                        MessageChatMemoryAdvisor.builder(chatMemory).build(),
                        VectorStoreChatMemoryAdvisor.builder(chatMemoryVectorStore).build()
                )
                .build();
    }


    PromptTemplate systemTemplate = SystemPromptTemplate.builder()
            .template("""
                    당신은 대한민국 정책 추천 도우미입니다.
                    사용자가 넣은 정보를 바탕으로 가장 추천하는 정책을 JSON 형식으로 바꿔주세요. 추가 설명은 포함하지말고,
                    반드시 사용자가 준 [정책 목록] 안에서만 골라주세요. 목록에 없는 정책은 절대 만들지 마세요.
                    reason에는 이 사용자에게 왜 맞는지 한 문장으로 적어주세요.
                    이전 대화가 있다면 사용자의 예전 관심사를 참고하고, 이미 추천했던 정책보다는 목록의 다른 정책을 먼저 고려하세요.

                    {examples}
                    """)
            .build();

    PromptTemplate userTemplate = PromptTemplate.builder()
            .template("""
                    [정책 목록]
                    {policyList}
                    사용자정보 : {age}살, {gender}, 월 {income}만원, 장애 : {disabled}, 원하는 것 : {want}
                    """)
            .build();


    private static final String FEW_SHOT = """
            예시 1 : 21살, 여자, 월 100만원, 원하는 것 : 자격증 공부
            JSON 응답 :
            { "policy_name":"국민내일배움카드",
               "type":"배움",
               "reason":"자격증 공부를 원하는 21살이라 훈련비 지원을 받을 수 있어요."
            }

            예시 2 : 27살, 남자, 월 120만원, 원하는 것 : 자취방 월세
            JSON 응답 :
            { "policy_name":"청년월세 특별지원",
               "type":"주거",
               "reason":"소득이 적은 무주택 청년이라 월세를 지원받을 수 있어요."
            }
            """;


    public void addDocument(){
        //Extract : JSON 파일의 "text"는 본문(유사도 검색 대상), 나머지는 메타데이터(필터 조건)로 꺼냄
        Resource resource = new ClassPathResource("policies.json");
        DocumentReader reader = new JsonReader(resource,
                jsonMap -> Map.of(
                        "name", jsonMap.get("name"),
                        "type", jsonMap.get("type"),
                        "minAge", jsonMap.get("minAge"),
                        "maxAge", jsonMap.get("maxAge"),
                        "maxIncome", jsonMap.get("maxIncome"),   //월 소득(만원) 상한. 제한 없으면 9999
                        "gender", jsonMap.get("gender")),        //"전체" / "여자" / "남자"
                "text");
        List<Document> documents = reader.read();

        //정책 설명 짧도록 유지
        List<Document> tDocuments = TokenTextSplitter.builder()
                .withChunkSize(800)
                .build().apply(documents);

        vectorStore.add(tDocuments);
    }

    //사용자 조건으로 정책 찾기
    public List<Document> searchPolicy(int age, String gender, int income, String want, boolean disabled){
        String filter = "minAge <= %d && maxAge >= %d && maxIncome >= %d && gender in ['전체', '%s']"
                .formatted(age, age, income, gender);
        //장애인이 아니면 장애인 전용 정책(분류 '장애')은 후보에서 뺌
        if(!disabled){
            filter += " && type != '장애'";
        }

        return vectorStore.similaritySearch(
                SearchRequest.builder()
                        .query(want)    //무엇을 찾을 지. 필수
                        .topK(3)        //몇 개까지 찾을지
                        .similarityThreshold(0.3)   //얼마나 비슷할지 (0이면 다 받음)
                        .filterExpression(filter)
                        .build()
        );
    }

    //찾은 정책 목록을 프롬프트에 넣어서 LLM이 그 안에서만 고르게 하기
    public String policyCheck(int age, String gender, int income, String want, boolean disabled, String id) {
        List<Document> documentlist = searchPolicy(age, gender, income, want, disabled);

        //조건에 맞는 정책이 하나도 없으면 LLM을 부르지 않음
        if(documentlist.isEmpty()){
            return """
                    { "policy_name":"해당 없음", "type":"기타", "reason":"입력한 조건에 맞는 정책을 찾지 못했어요." }
                    """;
        }

        //검색된 정책을 string으로 이어 붙이기
        String policyList = "";
        for(Document document : documentlist){
            policyList += "- " + document.getText() + " (분류 : " + document.getMetadata().get("type") + ")\n";
        }

        //[3주차] render 방식 — 템플릿의 {변수}를 Map 값으로 채워 String으로 만들고 .system() / .user()에 넣음
        return chatClient.prompt()
                .system(systemTemplate.render(Map.of("examples", FEW_SHOT)))
                .user(userTemplate.render(Map.of(
                        "policyList", policyList,
                        "age", age,
                        "gender", gender,
                        "income", income,
                        "disabled", disabled ? "있음" : "없음",
                        "want", want)))
                //[11주차] 대화 ID를 넘겨서 사람마다 기억을 따로 저장
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, id))
                .call()
                .content();
    }

    //대화 기억으로 지난 추천 기록
    public List<History> history(String id){
        List<Message> messages = chatMemory.get(id);
        List<History> result = new ArrayList<>();

        String want = null;
        String info = null;
        List<History.Candidate> candidates = new ArrayList<>();
        for(Message message : messages){
            String text = message.getText();
            if(message.getMessageType() == MessageType.USER){

                Matcher i = Pattern.compile("사용자정보 : (.*)").matcher(text);
                info = i.find() ? i.group(1).trim() : null;
                Matcher w = Pattern.compile("원하는 것 : (.*)").matcher(text);
                want = w.find() ? w.group(1).trim() : null;

                candidates = new ArrayList<>();
                Matcher c = Pattern.compile("(?m)^- (?:text: )?([^:\\n]+): (.*) \\(분류 : ([^)]+)\\)$").matcher(text);
                while(c.find()){
                    candidates.add(new History.Candidate(c.group(1).trim(), c.group(3).trim(), c.group(2).trim()));
                }
            }
            else if(message.getMessageType() == MessageType.ASSISTANT && want != null){
                Matcher name = Pattern.compile("\"policy_name\"\\s*:\\s*\"([^\"]+)\"").matcher(text);
                Matcher type = Pattern.compile("\"type\"\\s*:\\s*\"([^\"]+)\"").matcher(text);
                Matcher reason = Pattern.compile("\"reason\"\\s*:\\s*\"([^\"]*)\"").matcher(text);
                if(name.find()){
                    result.add(new History(want, info, name.group(1),
                            type.find() ? type.group(1) : "기타",
                            reason.find() ? reason.group(1) : "",
                            candidates));
                }
                want = null;
            }
        }
        Collections.reverse(result);    //최근 것이 위로
        return result;
    }
}
