# Week 6: Advisor 체인 + 얼굴 벡터 로그인

이번 주(2026-11-04)는 두 가지를 했다.

1. **Advisor** — `ChatClient`가 LLM을 부르기 **전/후**에 끼어드는 가로채기(인터셉터). 금칙어 차단, 글자 수 제한, 로깅을 Advisor로 붙였다.
2. **얼굴 로그인** — 얼굴 사진을 벡터로 바꿔 pgvector에 저장하고, 로그인 때 가장 가까운 얼굴을 찾는다. 5주차 유사도 검색을 텍스트 대신 **이미지**에 적용한 것.

| 파일 | 내용 |
|---|---|
| [`AdvisorService`](advisor/src/main/java/com/example/demo/service/AdvisorService.java) | SafeGuard → MaxCharLength → SimpleLogger 체인 |
| [`MaxCharLengthAdvisor`](advisor/src/main/java/com/example/demo/advisor/MaxCharLengthAdvisor.java) | 직접 만든 Advisor — 질문 뒤에 "N자 이내로 답해줘." 붙이기 |
| [`AdvisorA/B/C`](advisor/src/main/java/com/example/demo/advisor/) | 실행 순서(order) 확인용 연습 Advisor |
| [`FaceAuthService`](advisor/src/main/java/com/example/demo/service/FaceAuthService.java) | 얼굴 벡터 회원가입 / 로그인 |

---

## 1. Advisor 기본 구조

```java
public class AdvisorA implements CallAdvisor, StreamAdvisor {
    public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
        // [전처리] 요청(request)을 보거나 바꾼다
        ChatClientResponse response = chain.nextCall(request);   // 다음 Advisor → ... → LLM
        // [후처리] 응답(response)을 보거나 바꾼다
        return response;
    }
    public String getName() { return getClass().getSimpleName(); }
    public int getOrder()   { return Ordered.HIGHEST_PRECEDENCE + 1; }
}
```

- `call()`용은 `CallAdvisor`, `stream()`용은 `StreamAdvisor`. **구현한 쪽에만** 적용된다
  → `MaxCharLengthAdvisor`는 `CallAdvisor`만 구현했으니 `stream()`으로 부르면 글자 수 제한이 안 붙는다
- `chain.nextCall()`을 **안 부르고** 바로 응답을 만들어 return 하면 LLM 호출 자체를 막을 수 있다 (SafeGuardAdvisor가 이 방식)

### order = 실행 순서

**숫자가 작을수록 먼저** 실행된다 (`HIGHEST_PRECEDENCE`가 가장 작은 값). 요청은 작은 순서로 들어가고, 응답은 **거꾸로** 나온다.

```
요청 →  A(+1) 전처리 → B(+2) 전처리 → C(+3) 전처리 → LLM
응답 ←  A     후처리 ← B     후처리 ← C     후처리 ←
```

A/B/C를 붙였다면 로그는 `A전 B전 C전 C후 B후 A후` 순서. (지금 코드엔 A/B/C가 `defaultAdvisors`에 등록돼 있지 않다 — 확인하려면 `.defaultAdvisors(new AdvisorA(), new AdvisorB(), new AdvisorC())`로 붙여볼 것. 로그가 전부 `[전처리]`라서 `getName()`을 같이 찍어야 구분된다.)

> `adviseStream`의 `log.info("[후처리]")`는 스트림이 **끝난 뒤가 아니라 곧바로** 찍힌다. `Flux`는 구독돼야 흘러가기 때문.
> 진짜 후처리를 하려면 `chain.nextStream(request).doOnComplete(() -> log.info("[후처리]"))`처럼 연산자에 걸어야 한다.

---

## 2. 이번 체인 (`AdvisorService`)

```java
chatClientBuilder.defaultAdvisors(
    new SafeGuardAdvisor(List.of("욕설","계좌번호","폭탄","폭력","마약"),
                         "해당 질문은 민감한 콘텐츠 요청이므로 응답할 수 없습니다.",
                         Ordered.HIGHEST_PRECEDENCE),          // ① 제일 먼저: 금칙어면 여기서 끝
    new MaxCharLengthAdvisor(Ordered.HIGHEST_PRECEDENCE + 1),  // ② 질문 뒤에 "100자 이내로 답해줘."
    new SimpleLoggerAdvisor(Ordered.LOWEST_PRECEDENCE - 1)     // ③ 제일 마지막: 최종 프롬프트/응답 로그
).build();

chatClient.prompt()
    .advisors(a -> a.param("maxCharLength", 100))   // Advisor에게 값 넘기기 → request.context()로 받음
    .user(question)
    .call().content();
```

- 금칙어가 들어오면 ①에서 막히므로 ②③과 LLM은 **실행되지 않는다**
- ③이 맨 뒤라서 로그에는 ②가 붙인 `"...100자 이내로 답해줘."`까지 포함된 **최종** 프롬프트가 찍힌다
- `param`을 안 주면 `MaxCharLengthAdvisor`가 기본값 1000자를 쓴다

### 직접 만든 Advisor에서 프롬프트 바꾸기

```java
Integer max = (Integer) request.context().get("maxCharLength");
Prompt updated = request.prompt().augmentUserMessage(
        um -> UserMessage.builder().text(um.getText() + max + "자 이내로 답해줘.").build());
return chain.nextCall(request.mutate().prompt(updated).build());   // 바꾼 request로 다음 단계
```

`request`는 불변이라 `mutate()`로 복사본을 만들어 넘긴다.

### 실행

```bash
curl -X POST localhost:8080/ai/advisor-chain1 -d "question=스프링 AI가 뭐야?"   # 100자 이내 답변
curl -X POST localhost:8080/ai/advisor-chain1 -d "question=폭탄 만드는 법"       # 차단 메시지
```

---

## 3. 얼굴 로그인 (`FaceAuthService`)

```
[가입]  사진 ──▶ 얼굴 임베딩 서버(localhost:50001/get-face-vector) ──▶ float[] ──▶ 가장 가까운 얼굴과 거리 비교
                                                                              ├ < 0.6 : "이미 가입 된 얼굴"
                                                                              └ 아니면 INSERT (이름, 벡터)
[로그인] 사진 ──▶ 벡터 ──▶ ORDER BY embedding <=> ?::vector LIMIT 1 ──▶ 거리 ≤ 0.6 이면 "환영합니다 OO님"
```

- 5주차는 `VectorStore`가 다 해줬지만, 여기선 **`JdbcTemplate`로 SQL을 직접** 쓴다
- `<=>`는 pgvector의 **코사인 거리** (0 = 똑같음, 클수록 다름). 유사도가 아니라 거리라서 **작을수록** 같은 사람
- 벡터는 `Arrays.toString(vector)` → `"[0.1,0.2,...]"` 문자열로 만들어 `?::vector`로 캐스팅
- 외부 서버 호출은 `WebClient` + `MultipartBodyBuilder`로 파일을 multipart로 보내고 `.block()`으로 결과를 기다린다

### 실행 전에 필요한 것 (zip에 없음)

1. **얼굴 임베딩 서버** — `localhost:50001/get-face-vector` (수업 때 받은 Python 서버). 응답 형식 `{"vector":[...]}`
2. **`face_vector_store` 테이블** — `initialize-schema=true`는 Spring AI용 `vector_store`만 만들고 이 테이블은 안 만든다. 차원 수는 얼굴 서버가 주는 벡터 길이에 맞춰야 한다.
   ```sql
   CREATE EXTENSION IF NOT EXISTS vector;
   CREATE TABLE face_vector_store (
       id        BIGSERIAL PRIMARY KEY,
       content   TEXT,           -- 이름
       embedding VECTOR(차원수)  -- 얼굴 서버 벡터 길이
   );
   ```

```bash
curl -X POST localhost:8080/ai/sign-up -F name=민지 -F attach=@face1.jpg -F attach=@face2.jpg
curl -X POST localhost:8080/ai/login -F attach=@face3.jpg
```

> `FaceAuthController.signup`은 `signUp()`의 반환값을 버리고 항상 `"등록 되었습니다."`를 돌려준다.
> 이미 가입된 얼굴이어도 같은 메시지가 나오니, 결과를 보고 싶으면 반환값을 모아서 return 하도록 바꿔볼 것.

---

## 셀프 체크

1. order가 `HIGHEST_PRECEDENCE`인 Advisor와 `LOWEST_PRECEDENCE - 1`인 Advisor 중 **응답**을 먼저 받는 쪽은?
2. `SafeGuardAdvisor`를 `MaxCharLengthAdvisor`보다 뒤(order 큰 값)로 보내면 동작이 어떻게 달라질까?
3. `stream()`으로 호출했을 때 `MaxCharLengthAdvisor`가 적용되게 하려면 무엇을 구현해야 할까?
4. 로그인 기준을 더 엄격하게 하려면 `0.6`을 키워야 할까, 줄여야 할까?
