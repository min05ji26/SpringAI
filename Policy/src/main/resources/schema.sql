CREATE EXTENSION IF NOT EXISTS vector;
CREATE EXTENSION IF NOT EXISTS hstore;
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

CREATE TABLE IF NOT EXISTS policy_memory (
    id        uuid DEFAULT uuid_generate_v4() PRIMARY KEY,
    content   text,
    metadata  json,
    embedding vector(1024)
);

CREATE INDEX IF NOT EXISTS policy_memory_index
    ON policy_memory USING HNSW (embedding vector_cosine_ops);

CREATE TABLE IF NOT EXISTS member (
    id         TEXT PRIMARY KEY,
    password   TEXT NOT NULL,
    age        INT,
    gender     TEXT,
    income     INT,
    disabled   BOOLEAN DEFAULT FALSE,
    created_at TIMESTAMP DEFAULT now()
);
