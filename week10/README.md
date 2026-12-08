# Week 10: Tool Calling — 예산 맞춰 여행 추천하는 에이전트

이번 주(2026-12-02)는 **Tool Calling**을 했다. LLM이 답을 바로 만들지 않고, 내가 만든 자바 메서드(`@Tool`)를 **스스로 골라서 호출**하고, 그 결과를 보고 다음 행동을 정한다.

| 파일 | 내용 |
|---|---|
| [`TravelAgent`](tool/src/main/java/com/example/demo/TravelAgent.java) | 시스템 프롬프트 + `@Tool checkBudget` — 예산 안에 드는 숙박 등급을 찾는 에이전트 |
| [`TravelController`](tool/src/main/java/com/example/demo/TravelController.java) | `POST /travel/plan` |
| [`ReasoningStrippingToolCallingManager`](tool/src/main/java/com/example/demo/config/ReasoningStrippingToolCallingManager.java) | 툴 호출 사이에 gpt-oss의 `reasoningContent`를 지움 (Groq 에러 방지) |
| [`ReasoningStrippingChatMemory`](tool/src/main/java/com/example/demo/config/ReasoningStrippingChatMemory.java) | 대화 메모리에 저장할 때 같은 걸 지움 (지금은 사용 안 함) |

---

## 1. 툴 만들기 / 붙이기

```java
@Tool(description = "숙박 등급으로 실제 여행 경비를 계산해 예산과 비교한다. 결과(OVER/OK)와 실제 경비를 돌려준다.")
public String checkBudget(@ToolParam(description = "숙박 등급") String lodging) { ... }

chatClient.prompt()
    .user("%s %d 박 여행을 추천해줘. 예산은 %d 만원이야.".formatted(place, nights, budget))
    .tools(this)          // 이 객체의 @Tool 메서드를 LLM에게 알려줌
    .call().content();
```

- LLM이 보는 건 **메서드 이름 + `description` + 파라미터 설명**뿐이다. 설명을 잘 써야 제대로 호출한다
- `.tools(this)`는 이번 요청에만 붙인다. 모든 요청에 붙이려면 빌더에서 `.defaultTools(...)`

## 2. 동작 흐름

```
사용자: "제주 3박, 예산 30만원"
  └▶ LLM: checkBudget("호텔") 호출         → 3 × (10+5) = 45 > 30 → OVER
  └▶ LLM: checkBudget("모텔") 호출         → 3 × (5+5)  = 30 ≤ 30 → OK
  └▶ LLM: "모텔로 이런 일정 어때요..." 최종 답변
```

- 경비 = `박수 × (숙박비 + 1일 식비·교통비 5만원)`. 숙박비: 게스트하우스 3, 모텔 5, 호텔 10 (만원)
- 툴 호출 → 결과 전달 → 다시 LLM 호출의 반복은 **Spring AI가 알아서** 돌린다 (`ToolCallingManager`)
- 순서(호텔부터, OVER면 등급 변경)는 코드가 아니라 **시스템 프롬프트**로 지시한 것
- 콘솔의 `[판단] ...` 로그로 LLM이 몇 번, 어떤 등급으로 호출했는지 확인할 수 있다

## 3. 왜 Reasoning을 지우나

`gpt-oss`는 응답에 생각 과정(`reasoningContent`)을 같이 준다. 툴을 호출하면 이전 응답이 다음 요청에 **그대로 다시 실려 가는데**, Groq는 이 필드를 받으면 에러를 낸다. 그래서 `ToolCallingManager`를 감싸서(`delegate`) 그 키만 지우고 나머지(toolCalls, content)는 그대로 둔다.

## 실행

```bash
cd week10/tool && ./gradlew bootRun     # 포트 8081
curl -X POST localhost:8081/travel/plan -d "place=제주" -d "nights=3" -d "budget=30"
curl -X POST localhost:8081/travel/plan -d "place=부산" -d "nights=2" -d "budget=10"   # 게스트하우스도 OVER → "어렵습니다"
```

> 주의할 점
> - `nights`, `budget`을 **필드**에 저장해서 툴이 꺼내 쓴다. `TravelAgent`는 싱글톤이라 요청 두 개가 동시에 오면 값이 섞일 수 있다.
> - 표에 없는 등급(예: "리조트")이 오면 `getOrDefault`로 6만원으로 계산된다.

---

## 셀프 체크

1. `@Tool`의 `description`을 비우면 어떤 일이 생길까?
2. 3박, 예산 25만원이면 LLM은 `checkBudget`을 몇 번 부르고 무엇을 추천할까?
3. "호텔" 대신 "게스트하우스"부터 시작하게 하려면 코드의 어디를 바꿔야 할까?
4. 날씨를 알려주는 툴을 하나 더 붙이려면 무엇을 추가하면 될까?
