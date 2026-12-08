# Week 8: 대화 기억 저장소 비교 + 키오스크 + RAG 기초

이번 주(2026-11-18)는 7주차 프로젝트를 이어서 세 가지를 했다.

1. **대화 기억 저장소 바꿔 보기** — JDBC 말고 **벡터DB**, **Cassandra**에도 대화를 저장
2. **키오스크** — 매장 안내를 대화 기억에 미리 심어 두고 주문을 받는 예제
3. **RAG 기초** — 문서를 올리면 ETL(추출→변환→적재)로 벡터DB에 넣고, `QuestionAnswerAdvisor`로 그 문서를 참고해 답하기

| 파일 | 내용 |
|---|---|
| [`AiService2`](rag/src/main/java/com/example/demo/service/AiService2.java) | JDBC 대화 기억 (7주차와 같음) |
| [`AiService3`](rag/src/main/java/com/example/demo/service/AiService3.java) | `VectorStoreChatMemoryAdvisor` — 대화를 벡터로 저장 |
| [`AiService4`](rag/src/main/java/com/example/demo/service/AiService4.java) | `CassandraChatMemoryRepository` |
| [`KioskService`](rag/src/main/java/com/example/demo/service/KioskService.java) | `chatMemory.add()`로 안내 심기 / `clear()`로 초기화 |
| [`RagService`](rag/src/main/java/com/example/demo/service/RagService.java) | ETL + `QuestionAnswerAdvisor` |

---

## 1. 대화 기억 저장소 3가지

| | 서비스 | 어떻게 기억? | 엔드포인트 |
|---|---|---|---|
| JDBC | `AiService2` | 최근 N개를 **순서대로** 붙임 (`MessageChatMemoryAdvisor`) | `/ai/chat2` |
| 벡터DB | `AiService3` | 지금 질문과 **비슷한** 지난 대화만 찾아서 붙임 (`VectorStoreChatMemoryAdvisor`) | `/ai/chat3` |
| Cassandra | `AiService4` | JDBC와 같은 방식, 저장소만 Cassandra (`time-to-live=60s` → 60초 뒤 자동 삭제) | `/ai/chat4` |

```java
// 벡터 대화 기억: 대화 전용 테이블을 따로 지정
VectorStore vectorStore = PgVectorStore.builder(jdbcTemplate, embeddingModel)
        .initializeSchema(false)
        .vectorTableName("chat_memory_vector_store")
        .dimensions(1024)          // bge-m3 임베딩 차원
        .build();
chatClientBuilder.defaultAdvisors(VectorStoreChatMemoryAdvisor.builder(vectorStore).build(), ...);
```

- 앞의 두 개는 `ChatMemory`(Repository + Window)를 넘기고, 벡터 방식은 **`VectorStore`를 바로** 넘긴다
- 임베딩은 Ollama `bge-m3`(1024차원) → `ollama pull bge-m3` 필요
- 저장소가 둘 이상이면 어느 걸 쓸지 모호하므로 `ChatMemoryConfig`에서 `@Qualifier("cassandraChatMemoryRepository")`로 골랐다

---

## 2. 키오스크 (대화 기억에 미리 심기)

```java
chatMemory.add(id, List.of(
        new UserMessage("[매장 안내]" + info),
        new AssistantMessage("안내 확인했어요!")));   // 이미 대화한 것처럼 넣어 둠
...
chatMemory.clear(id);                                   // 손님이 끝나면 초기화
```

> 수업 코드의 `KioskController.chat`은 `service.chat(id, order)`로 **인자 순서가 바뀌어 있고**(서비스는 `chat(question, id)`), 답 대신 `"안내 심기 완료"`를 돌려준다. 제대로 하려면 `return service.chat(order, id);`.

---

## 3. RAG 기초 (ETL + QuestionAnswerAdvisor)

```java
// Extract: 업로드 파일 → Document
List<Document> documents = new TextReader(new ByteArrayResource(file.getBytes())).read();
// Transform: 토큰 기준으로 잘게 자르기
List<Document> chunks = TokenTextSplitter.builder().withChunkSize(800).build().apply(documents);
// Load: 벡터DB에 저장 (임베딩은 자동)
vectorStore.add(chunks);

// 질문할 때: 비슷한 조각을 찾아 프롬프트에 붙여 줌
chatClient.prompt().user(question)
        .advisors(QuestionAnswerAdvisor.builder(vectorStore).build())
        .call().content();
```

- 5주차엔 `similaritySearch`로 **직접** 찾았고, 여기선 Advisor가 검색→프롬프트 붙이기를 **대신** 해 준다
- `spring.ai.vectorstore.pgvector.initialize-schema=false` → `vector_store` 테이블이 1024차원으로 미리 있어야 한다

```bash
curl -X POST localhost:8080/rag/etl -F "file=@문서.txt"
curl -X POST localhost:8080/rag/chat -d "question=문서에 뭐라고 나와 있어?"
```

### 실행 전에 필요한 것

- PostgreSQL + pgvector, Ollama(`bge-m3`), Cassandra(`localhost:9042`, keyspace `spring_ai`)
- `chat_memory_vector_store` 테이블 (`initializeSchema(false)`라 자동으로 안 만들어짐)
  ```sql
  CREATE EXTENSION IF NOT EXISTS vector;
  CREATE EXTENSION IF NOT EXISTS "uuid-ossp";
  CREATE TABLE IF NOT EXISTS chat_memory_vector_store (
      id        uuid DEFAULT uuid_generate_v4() PRIMARY KEY,
      content   text,
      metadata  json,
      embedding vector(1024)
  );
  ```
  (Policy에서는 같은 구조를 `policy_memory`라는 이름으로 [schema.sql](../Policy/src/main/resources/schema.sql)에 만들어 둠)
