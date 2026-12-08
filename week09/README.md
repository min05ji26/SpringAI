# Week 9: 고급 RAG + Tool Calling 기초 + MCP

이번 주(2026-11-25)는 프로젝트가 5개다.

| 폴더 | 내용 | 포트 |
|---|---|---|
| [`rag`](rag/) | 8주차 프로젝트 이어서 — PDF 읽기 + `RetrievalAugmentationAdvisor`(쿼리 재작성·확장) | 8080 |
| [`tool`](tool/) | Tool Calling 기초 — `@Tool`로 현재 시간 알려주기 | 8080 |
| [`mcp-server`](mcp-server/) | 같은 도구를 **MCP 서버**로 공개 (`@McpTool`) | 8081 |
| [`mcp-client`](mcp-client/) | 위 MCP 서버의 도구를 가져다 쓰는 클라이언트 | 8080 |
| [`mcp-client-kakao`](mcp-client-kakao/) | 카카오 PlayMCP의 도구를 쓰는 클라이언트 (토큰 인증) | 8080 |

---

## 1. 고급 RAG (`rag/RagService2`)

8주차 `QuestionAnswerAdvisor`는 질문을 **그대로** 검색했다. `RetrievalAugmentationAdvisor`는 검색 **전에** 질문을 다듬을 수 있다.

```java
RetrievalAugmentationAdvisor ragAdvisor = RetrievalAugmentationAdvisor.builder()
        .queryTransformers(rewriteQueryTransformer)   // ① 질문을 검색하기 좋게 다시 씀
        .queryExpander(multiQueryExpander)            // ② 비슷한 질문 3개 더 만들기 (원래 질문 포함)
        .documentRetriever(VectorStoreDocumentRetriever.builder()
                .vectorStore(vectorStore)
                .similarityThreshold(0.0)
                .topK(3)
                .build())                             // ③ 각 질문으로 벡터 검색
        .build();
```

| 부품 | 하는 일 |
|---|---|
| `RewriteQueryTransformer` | 장황한 질문 → 검색용 짧은 질문 |
| `TranslationQueryTransformer` | 질문을 `targetLanguage`로 번역 (코드에서 만들긴 했지만 **안 붙임**) |
| `MultiQueryExpander` | 질문 하나를 여러 표현으로 늘려 검색 누락을 줄임 |
| `VectorStoreDocumentRetriever` | 실제 검색 — 5주차 `SearchRequest`의 `topK`·`similarityThreshold`와 같은 옵션 |

- 변환·확장도 LLM을 부르므로 `ChatClient.builder(chatModel)`을 따로 넘긴다
- ETL은 `PagePdfDocumentReader`로 바뀌어 **PDF**를 읽고, 조각 크기는 400 토큰

```bash
curl -X POST localhost:8080/rag2/etl -F "file=@문서.pdf"
curl -X POST localhost:8080/rag2/chat -d "question=..."
```

---

## 2. Tool Calling 기초 (`tool`)

```java
@Component
public class DateTimeTools {
    @Tool(description = "현재 날짜와 시간 정보를 제공합니다.")
    public String getCurrentDateTime() { return LocalDateTime.now().toString(); }

    @Tool(description = "지정된 시간에 사용자 알람을 설정합니다.")
    public void setAlarm(@ToolParam(description = "ISO-8601 형식의 시간") String time) { ... }
}

chatClient.prompt().user(q).tools(timeTools).call().content();
```

- LLM은 오늘 날짜를 모른다 → "지금 몇 시야?"라고 물으면 LLM이 `getCurrentDateTime`을 **스스로 골라 호출**하고 그 결과로 답한다
- `description`이 LLM이 도구를 고르는 기준이라 중요하다
- `ReasoningStrippingToolCallingManager`: gpt-oss의 추론 내용이 도구 호출 기록에 섞여 에러 나는 걸 막는 설정 (수업 제공)
- 이 내용을 키워서 만든 게 [10주차 여행 에이전트](../week10/)

---

## 3. MCP (Model Context Protocol)

도구를 **내 앱 안**에 두는 게 Tool Calling이라면, MCP는 도구를 **다른 서버**에 두고 여러 앱이 가져다 쓰는 방식이다.

```
mcp-client (8080) ──SSE──▶ mcp-server (8081)
   ChatClient                 @McpTool getCurrentDateTime / setAlarm
   .defaultTools(toolCallbackProvider)
```

| | 서버 (`mcp-server`) | 클라이언트 (`mcp-client`) |
|---|---|---|
| 의존성 | `spring-ai-starter-mcp-server-webmvc` | `spring-ai-starter-mcp-client-webflux` |
| 코드 | `@Tool` 대신 `@McpTool`, `@McpToolParam` | `ToolCallbackProvider`를 주입받아 `.defaultTools(...)` |
| 설정 | `spring.ai.mcp.server.name` | `spring.ai.mcp.client.sse.connections.server1.url=http://localhost:8081` |

- 클라이언트 코드에는 `DateTimeTools`가 **없다**. 서버에서 도구 목록을 받아 오기 때문
- 서버를 먼저 띄우고 클라이언트를 띄워야 한다

### 카카오 PlayMCP (`mcp-client-kakao`)

- `streamable-http`로 `https://playmcp.kakao.com`에 연결
- `PlayMcpAuthFilter`가 모든 요청 헤더에 `Bearer 토큰`을 붙인다 (`WebClient` 필터)
- 토큰은 `secret.properties`의 `PLAYMCP_TOKEN` (git 제외)

```bash
cd week09/mcp-server && ./gradlew bootRun      # 터미널 1
cd week09/mcp-client && ./gradlew bootRun      # 터미널 2
curl -X POST localhost:8080/ai/chat -d "q=지금 몇 시야?"
```
