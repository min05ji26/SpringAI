# SpringAI

Spring + LLM 학습 기록. 주차별로 폴더를 나눠서 정리한다.

## 주차별 정리

| 주차 | 주제 | 정리 |
|------|------|------|
| 1주차 | LLM 연동 + 채팅 UI 테스트 | [week01](week01/) |
| 2주차 | ChatModel vs ChatClient, call() vs stream() | [week02](week02/) |
| 3주차 | Ollama 로컬 모델 + PromptTemplate | [week03](week03/) |
| 4주차 | 퓨샷·스텝백 프롬프트 + Output Converter | [week04](week04/) |
| 5주차 | 임베딩 + pgvector 유사도 검색 (+ Output Converter 복습) | [week05](week05/) |
| 6주차 | Advisor 체인 (SafeGuard·글자 수 제한·로깅) + 얼굴 벡터 로그인 | [week06](week06/) |
| 7주차 | 대화 기억(JDBC ChatMemory) + 응답 마스킹 Advisor | [week07](week07/) |
| 8주차 | 대화 기억 저장소 비교(JDBC·벡터·Cassandra) + 키오스크 + RAG 기초 | [week08](week08/) |
| 9주차 | 고급 RAG(쿼리 재작성·확장) + Tool Calling 기초 + MCP 서버/클라이언트 | [week09](week09/) |
| 10주차 | Tool Calling — 예산 맞춰 여행 추천 에이전트 | [week10](week10/) |

## 과제

| 과제 | 내용 | 정리 |
|------|------|------|
| 정책 추천 | 나이·성별·월 소득 → 맞춤 정책 추천 API + UI (퓨샷) | [Policy](Policy/) |

## 공통 실행 메모

- 각 주차 폴더는 독립된 Gradle 프로젝트다. (5주차는 `week05/book`·`week05/vectorstore`, 9주차는 `week09` 아래 5개)
- IntelliJ에서는 루트에 `secret.properties`(git 제외)를 두면 키를 자동으로 읽는다 (Policy, week05~10 적용).
- API 키는 코드에 넣지 않고 환경변수로 주입한다. 실행 전 `OPEN_API_KEY` 설정 필요.
  ```bash
  export OPEN_API_KEY=발급받은_키
  ./gradlew bootRun
  ```
