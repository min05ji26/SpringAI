# Week 7: 대화 기억(ChatMemory) + 응답 마스킹 Advisor

이번 주(2026-11-11)는 두 가지를 했다.

1. **대화 기억** — LLM은 원래 앞에 한 말을 기억하지 못한다. `MessageChatMemoryAdvisor`가 지난 대화를 꺼내 프롬프트에 붙여 주고, 대화는 **JDBC(PostgreSQL)** 에 저장한다.
2. **마스킹 Advisor** — LLM 응답에 전화번호·주민번호·이메일이 있으면 `***`로 가리는 Advisor를 직접 만들었다. 6주차 Advisor의 **후처리** 예제.

| 파일 | 내용 |
|---|---|
| [`AiService`](chatmemory/src/main/java/com/example/demo/service/AiService.java) | 기억 없는 버전 (기억 부분이 주석 처리돼 있음) — 비교용 |
| [`AiService2`](chatmemory/src/main/java/com/example/demo/service/AiService2.java) | `JdbcChatMemoryRepository` + `MessageChatMemoryAdvisor` |
| [`ChatMemoryConfig`](chatmemory/src/main/java/com/example/demo/config/ChatMemoryConfig.java) | 기본 `ChatMemory` 빈 (최근 20개) |
| [`ReasoningStrippingChatMemory`](chatmemory/src/main/java/com/example/demo/config/ReasoningStrippingChatMemory.java) | gpt-oss의 추론 내용(reasoningContent)은 빼고 저장 |
| [`MaskingAdvisor`](chatmemory/src/main/java/com/example/demo/advisor/MaskingAdvisor.java) | 응답에서 개인정보 가리기 |

---

## 1. 대화 기억 구조

```java
ChatMemory chatMemory = MessageWindowChatMemory.builder()
        .chatMemoryRepository(jdbcChatMemoryRepository)   // 어디에 저장? → DB
        .maxMessages(30)                                   // 최근 몇 개까지 기억?
        .build();

chatClient = chatClientBuilder
        .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory).build(), ...)
        .build();

chatClient.prompt().user(question)
        .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, userId))   // 누구 대화인지
        .call().content();
```

세 가지 역할이 나뉘어 있다.

| 이름 | 역할 |
|---|---|
| `ChatMemoryRepository` | **저장소**. `JdbcChatMemoryRepository`면 DB 테이블(`SPRING_AI_CHAT_MEMORY`)에 저장 |
| `MessageWindowChatMemory` | **몇 개까지** 기억할지 (`maxMessages`). 넘치면 오래된 것부터 버림 |
| `MessageChatMemoryAdvisor` | LLM 부르기 **전**에 지난 대화를 붙이고, **후**에 새 질문·답을 저장 |

- `CONVERSATION_ID`가 같으면 같은 대화로 본다. 다른 아이디로 물으면 기억이 이어지지 않는다
- `AiController`는 `HttpSession` ID를, `AiController2/3`은 화면에서 받은 `userId`/`memberId`를 대화 ID로 쓴다
- `spring.ai.chat.memory.repository.jdbc.initialize-schema=always` → 앱이 뜰 때 대화 테이블을 자동으로 만든다

### 실행

```bash
curl -X POST localhost:8080/ai/chat2 -d "userId=minji" -d "question=내 이름은 민지야"
curl -X POST localhost:8080/ai/chat2 -d "userId=minji" -d "question=내 이름이 뭐라고?"   # 민지
curl -X POST localhost:8080/ai/chat2 -d "userId=other" -d "question=내 이름이 뭐라고?"   # 모름
```

---

## 2. 마스킹 Advisor (후처리)

```java
ChatClientResponse res = chain.nextCall(request);              // 먼저 LLM 답을 받고
String answer = res.chatResponse().getResult().getOutput().getText();
String masked = answer
        .replaceAll("01\\d[-\\s]?\\d{3,4}[-\\s]?\\d{4}", "010-****-****")  // 전화
        .replaceAll("\\d{6}[-\\s]?\\d{7}", "******-*******")              // 주민
        .replaceAll("[\\w.]+@[\\w.]+", "***@***");                         // 이메일
return new ChatClientResponse(new ChatResponse(List.of(new Generation(new AssistantMessage(masked)))),
                              res.context());                  // 바꾼 답으로 새 응답
```

- 6주차 `MaxCharLengthAdvisor`는 `chain.nextCall()` **전**에 질문을 바꿨고(전처리), 이건 **후**에 답을 바꾼다(후처리)
- `CallAdvisor`만 구현했으니 `stream()`에는 적용되지 않는다

```bash
curl -X POST localhost:8080/ai/masking -d "question=예시 전화번호 010-1234-5678 하나 적어줘"
```
