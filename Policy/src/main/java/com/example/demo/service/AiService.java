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

/*
 * 추천에 관한 실제 일은 전부 여기서 한다. (컨트롤러는 요청을 받고 '누구인지'만 정해서 넘김)
 *
 *   ① addDocument()   정책 넣기        : policies.json → 벡터 DB (12주차 ETL)
 *   ② searchPolicy()  후보 찾기        : 조건 필터 + 유사도 검색 (6주차)
 *   ③ policyCheck()   맞춤 추천        : 후보 3개 안에서 AI가 1개 선택 (2·3·4·5주차, RAG)
 *   ④ SafeGuard       안전장치         : 생성자에서 Advisor로 등록 (10주차)
 *   ⑤ 대화 기억        Advisor 2개      : 생성자에서 Advisor로 등록 (11·12주차)
 *   ⑦ history()       지난 추천 기록    : 저장된 대화 기억을 꺼내 목록으로 (11주차)
 *
 * 사용하는 모델
 *   - 답변(채팅) : Groq gpt-oss-120b  (application.properties : spring.ai.model.chat=openai)
 *   - 임베딩      : Ollama bge-m3      (spring.ai.model.embedding=ollama, 문장 → 숫자 1024개)
 */
@Service
public class AiService {
    private ChatClient chatClient;
    //대화 기억. 추천할 때 Advisor가 쓰고, '지난 추천 기록'을 보여줄 때도 꺼내 씀 (KioskService 처럼 필드로 둠)
    private ChatMemory chatMemory;

    //정책 113개가 들어 있는 벡터 저장소 (테이블 policy_store, application.properties의 table-name)
    //스프링이 자동으로 만들어 주입해 줌
    @Autowired
    private VectorStore vectorStore;

    /*
     * 생성자 : ChatClient를 만들면서 Advisor 3개를 '기본으로' 붙인다.
     * 한 번 붙여 두면 chatClient.prompt()...call() 할 때마다 자동으로 아래 순서로 끼어든다.
     *
     *   요청 → ① SafeGuardAdvisor (금지어 검사, 걸리면 여기서 끝)
     *        → ② MessageChatMemoryAdvisor (최근 대화를 붙임)
     *        → ③ VectorStoreChatMemoryAdvisor (비슷한 예전 대화를 붙임)
     *        → Groq LLM 호출
     *        → 답변이 돌아오면 ②③이 이번 질문과 답변을 각각 저장 (다음 추천 때 사용)
     */
    public AiService(
            JdbcChatMemoryRepository jdbcChatMemoryRepository,
            JdbcTemplate jdbcTemplate,
            EmbeddingModel embeddingModel,
            ChatClient.Builder chatClientbuilder){

        //[11주차] 최근 대화 기억 (AiService2 방식)
        //  - JdbcChatMemoryRepository : 대화를 DB 테이블 spring_ai_chat_memory 에 '글자 그대로' 저장
        //                               (테이블은 properties의 initialize-schema=always 로 자동 생성)
        //  - maxMessages(30)           : 최근 메시지 30개(질문+답변 15번)만 프롬프트에 붙임. 오래된 건 밀려남
        chatMemory = MessageWindowChatMemory.builder()
                .chatMemoryRepository(jdbcChatMemoryRepository)
                .maxMessages(30)
                .build();

        //[12주차] 예전 대화 기억용 벡터 저장소 (AiService3 방식)
        //  - 정책 저장소(policy_store)와 섞이지 않게 테이블을 따로 둠
        //  - initializeSchema(false) : Spring AI가 테이블을 만들지 않음 → schema.sql 이 policy_memory 테이블을 만듦
        //  - dimensions(1024)        : bge-m3 임베딩 벡터 길이와 같아야 함 (다르면 저장 에러)
        VectorStore chatMemoryVectorStore = PgVectorStore.builder(jdbcTemplate, embeddingModel)
                .initializeSchema(false)
                .schemaName("public")
                //벡터 테이블 이름 (바꾸면 schema.sql 의 테이블 이름도 같이 바꿔야 함)
                .vectorTableName("policy_memory")
                .dimensions(1024)
                .build();

        this.chatClient = chatClientbuilder
                .defaultAdvisors(
                        //[10주차] SafeGuardAdvisor (AdvisorService 방식)
                        //  - 금지어 : 프롬프트 '전체'(system + user)를 검사함
                        //            → 정책 설명에 들어 있는 단어(예: '계좌')를 넣으면 모든 추천이 막히므로
                        //              '계좌번호'처럼 구체적으로 씀
                        //  - 거절 메시지 : 화면이 JSON을 카드로 그리기 때문에 JSON 모양으로 씀
                        //  - HIGHEST_PRECEDENCE : 가장 먼저 실행 → 걸리면 LLM을 부르지 않고,
                        //                         뒤의 기억 Advisor도 안 돌아서 거절된 질문은 기억에 남지 않음
                        new SafeGuardAdvisor(
                                List.of("주민등록번호","계좌번호","카드번호","비밀번호","마약","폭탄","메롱"),
                                """
                                { "policy_name":"요청 거절", "type":"차단", "reason":"해당 질문은 민감한 콘텐츠 요청이므로 응답할 수 없습니다." }
                                """,
                                Ordered.HIGHEST_PRECEDENCE),
                        //[11주차] 최근 대화 30개를 꺼내 프롬프트에 붙이고, 끝나면 이번 대화를 저장
                        MessageChatMemoryAdvisor.builder(chatMemory).build(),
                        //[12주차] 이번 질문과 '비슷한' 예전 대화를 policy_memory 에서 찾아 붙이고, 끝나면 벡터로 저장
                        //         (몇 개 꺼낼지 따로 설정하지 않아서 기본값 20개)
                        VectorStoreChatMemoryAdvisor.builder(chatMemoryVectorStore).build()
                )
                .build();
    }


    //[4주차] SystemPromptTemplate : 매번 같은 '역할과 규칙' (고정)
    //  프롬프트로 건 제약
    //   - "목록 안에서만 골라라, 만들지 마라" → AI가 없는 정책을 지어내지 못하게
    //   - "JSON 형식, 추가 설명 없이"        → 화면이 { } 부분을 잘라 파싱할 수 있게
    //   - "reason은 한 문장"                  → 카드에 짧게 표시
    //   - "이미 추천한 정책보다 다른 정책 먼저" → 대화 기억과 함께 써서 같은 사람에게 반복 추천을 줄임
    //  {examples} 자리에는 아래 FEW_SHOT 이 들어감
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

    //[4주차] PromptTemplate : 요청마다 바뀌는 값은 {변수}로
    //  {policyList} : 벡터 검색으로 찾은 후보 정책 3개
    //  나머지        : 화면에서 받은 사용자 정보
    //  (이 '사용자정보 : ...' 줄과 후보 줄은 대화 기억에 그대로 저장되어, history()에서 다시 꺼내 씀)
    PromptTemplate userTemplate = PromptTemplate.builder()
            .template("""
                    [정책 목록]
                    {policyList}
                    사용자정보 : {age}살, {gender}, 월 {income}만원, 장애 : {disabled}, 원하는 것 : {want}
                    """)
            .build();


    //[5주차] 퓨샷 예시 2개 : 답을 { policy_name, type, reason } JSON 모양으로 고정
    //  템플릿 안에 JSON의 { }를 그대로 쓰면 {변수}로 착각해서 에러가 나므로,
    //  4주차 {format} 처럼 '변수 값'으로 넘김 (값 안의 { }는 해석하지 않음)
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


    /*
     * ① 정책 넣기 [12주차 ETL — RagService.etl() 방식]   POST /policy/add
     *   Extract   : resources/policies.json (2026년 정책 113개)을 JsonReader로 읽어 Document로
     *   Transform : TokenTextSplitter로 긴 설명은 자름
     *   Load      : vectorStore.add() → Ollama가 벡터로 바꿔 policy_store 에 저장
     * 주의 : 부를 때마다 또 넣으므로 처음 한 번만 호출 (두 번 누르면 중복 저장)
     */
    public void addDocument(){
        //Extract : JSON 파일의 "text"는 본문(유사도 검색 대상), 나머지는 메타데이터(필터 조건)로 꺼냄
        Resource resource = new ClassPathResource("policies.json");
        DocumentReader reader = new JsonReader(resource,
                jsonMap -> Map.of(
                        "name", jsonMap.get("name"),
                        "type", jsonMap.get("type"),             //분류 (주거·취업·장애 …) → 장애 필터에 씀
                        "minAge", jsonMap.get("minAge"),         //대상 나이 하한
                        "maxAge", jsonMap.get("maxAge"),         //대상 나이 상한
                        "maxIncome", jsonMap.get("maxIncome"),   //월 소득(만원) 상한. 제한 없으면 9999
                        "gender", jsonMap.get("gender")),        //"전체" / "여자" / "남자"
                "text");
        List<Document> documents = reader.read();

        //Transform : 800토큰보다 긴 설명은 잘게 자름 (정책 설명이 짧아서 대부분 그대로, 메타데이터는 유지됨)
        List<Document> tDocuments = TokenTextSplitter.builder()
                .withChunkSize(800)
                .build().apply(documents);

        //Load
        vectorStore.add(tDocuments);
    }

    /*
     * ② 후보 찾기 [6주차 벡터 검색]   POST /policy/search (화면 후보 목록) / policyCheck()에서도 사용
     *   - 정확해야 하는 조건(나이·소득·성별·장애) → filterExpression 으로 거르고
     *   - 표현이 다양한 '원하는 도움'              → 유사도로 찾는다
     */
    public List<Document> searchPolicy(int age, String gender, int income, String want, boolean disabled){
        //나이 : 대상 나이 범위 안 / 소득 : 상한 이하 / 성별 : '전체' 대상이거나 내 성별 대상
        String filter = "minAge <= %d && maxAge >= %d && maxIncome >= %d && gender in ['전체', '%s']"
                .formatted(age, age, income, gender);
        //장애인이 아니면 장애인 전용 정책(분류 '장애')은 후보에서 뺌
        if(!disabled){
            filter += " && type != '장애'";
        }

        return vectorStore.similaritySearch(
                SearchRequest.builder()
                        .query(want)    //무엇을 찾을 지. 필수 (Ollama가 벡터로 바꿔 비교)
                        .topK(3)        //몇 개까지 찾을지 → 후보 최대 3개
                        .similarityThreshold(0.3)   //얼마나 비슷할지. 0.3 미만은 버림 (0이면 다 받음)
                        .filterExpression(filter)   //위에서 만든 조건
                        .build()
        );
    }

    /*
     * ③ 맞춤 추천 [RAG]   POST /policy/reco
     *   1) searchPolicy()로 후보 찾기
     *   2) 후보가 0개면 LLM을 부르지 않고 '해당 없음'을 바로 돌려줌 (불필요한 호출 방지)
     *   3) 후보를 글자로 이어 붙여 프롬프트에 넣고 → AI는 그 안에서만 1개 선택
     *   4) 결과는 JSON '문자열' → 화면(index.html)이 { } 부분만 잘라 파싱해서 카드로 그림
     *   id : 대화 기억 이름표. 로그인했으면 회원 아이디, 아니면 세션 ID (AiController에서 정해서 넘김)
     */
    public String policyCheck(int age, String gender, int income, String want, boolean disabled, String id) {
        List<Document> documentlist = searchPolicy(age, gender, income, want, disabled);

        //조건에 맞는 정책이 하나도 없으면 LLM을 부르지 않음
        if(documentlist.isEmpty()){
            return """
                    { "policy_name":"해당 없음", "type":"기타", "reason":"입력한 조건에 맞는 정책을 찾지 못했어요." }
                    """;
        }

        //검색된 정책을 string으로 이어 붙이기 → "- 설명 (분류 : 주거)" 한 줄씩
        String policyList = "";
        for(Document document : documentlist){
            policyList += "- " + document.getText() + " (분류 : " + document.getMetadata().get("type") + ")\n";
        }

        //[3주차] render 방식 — 템플릿의 {변수}를 Map 값으로 채워 String으로 만들고 .system() / .user()에 넣음
        //[2주차] .call().content() — LLM을 한 번 호출하고 답변 글자를 받음
        //  (이 호출 순간 생성자에서 붙인 Advisor 3개가 자동으로 끼어듦)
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

    /*
     * ⑦ 지난 추천 기록 [11주차 chatMemory.get]   GET /policy/history
     *   대화 기억에는 (내가 보낸 질문, AI 답변)이 번갈아 저장되어 있음
     *     질문(USER)      : userTemplate 그대로 → "사용자정보 : ...", "원하는 것 : ...", 후보 줄들
     *     답변(ASSISTANT) : JSON → policy_name, type, reason
     *   이걸 정규식으로 꺼내 History 한 건으로 묶는다.
     *   - 새로 추천하지 않음 (저장된 내용만 보여줌, AI 호출 없음)
     *   - maxMessages(30) 창 안에 있는 기록만 보임
     *   - SafeGuard에 걸린 질문은 저장되지 않으므로 목록에 없음
     */
    public List<History> history(String id){
        List<Message> messages = chatMemory.get(id);
        List<History> result = new ArrayList<>();

        String want = null;
        String info = null;
        List<History.Candidate> candidates = new ArrayList<>();
        for(Message message : messages){
            String text = message.getText();
            if(message.getMessageType() == MessageType.USER){

                //"사용자정보 : 24살, 여자, ..., 원하는 것 : 자취방 월세"
                Matcher i = Pattern.compile("사용자정보 : (.*)").matcher(text);
                info = i.find() ? i.group(1).trim() : null;
                Matcher w = Pattern.compile("원하는 것 : (.*)").matcher(text);
                want = w.find() ? w.group(1).trim() : null;

                //"[정책 목록]" 아래 줄들 : "- text: 정책명: 설명 (분류 : 주거)" → 그때의 후보
                candidates = new ArrayList<>();
                Matcher c = Pattern.compile("(?m)^- (?:text: )?([^:\\n]+): (.*) \\(분류 : ([^)]+)\\)$").matcher(text);
                while(c.find()){
                    candidates.add(new History.Candidate(c.group(1).trim(), c.group(3).trim(), c.group(2).trim()));
                }
            }
            //바로 앞 질문과 짝이 되는 AI 답변에서 추천 정책·분류·이유 꺼내기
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
