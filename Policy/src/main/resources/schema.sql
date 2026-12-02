-- 앱이 켜질 때 없으면 만든다 (spring.sql.init.mode=always). 이미 있으면 그대로 둠
CREATE EXTENSION IF NOT EXISTS vector;
CREATE EXTENSION IF NOT EXISTS hstore;
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

-- [12주차] 대화기억-VectorStore 생성 SQL
-- AiService에서 initializeSchema(false) 로 만들기 때문에 테이블은 여기서 미리 만들어 둠
-- 1024 = 임베딩 모델 bge-m3 의 벡터 길이 (AiService의 dimensions(1024)와 같아야 함)
CREATE TABLE IF NOT EXISTS chat_memory_vector_store (
    id        uuid DEFAULT uuid_generate_v4() PRIMARY KEY,
    content   text,
    metadata  json,
    embedding vector(1024)
);

CREATE INDEX IF NOT EXISTS chat_memory_vector_store_index
    ON chat_memory_vector_store USING HNSW (embedding vector_cosine_ops);

-- 회원 테이블 (회원가입 / 로그인)
-- password 는 BCrypt로 암호화한 값을 저장 (DB를 봐도 원래 비밀번호를 알 수 없음)
-- 나이·성별·소득·장애 여부는 로그인하면 추천 입력칸에 자동으로 채워 줌
CREATE TABLE IF NOT EXISTS member (
    id         TEXT PRIMARY KEY,
    password   TEXT NOT NULL,
    age        INT,
    gender     TEXT,
    income     INT,
    disabled   BOOLEAN DEFAULT FALSE,
    created_at TIMESTAMP DEFAULT now()
);
