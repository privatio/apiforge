CREATE TABLE executions (
    id            VARCHAR(100) PRIMARY KEY,
    collection_id VARCHAR(100),
    status        VARCHAR(20) NOT NULL,
    total         INTEGER     NOT NULL,
    created_at    TIMESTAMP   NOT NULL,
    completed_at  TIMESTAMP
);

CREATE TABLE execution_results (
    id                    BIGSERIAL PRIMARY KEY,
    execution_id          VARCHAR(100) NOT NULL REFERENCES executions (id) ON DELETE CASCADE,
    idx                   INTEGER      NOT NULL,
    request_id            VARCHAR(100),
    request_name          VARCHAR(255),
    status                VARCHAR(20)  NOT NULL,
    http_status           INTEGER      NOT NULL,
    duration_ms           BIGINT       NOT NULL,
    response_size_bytes   BIGINT       NOT NULL,
    response_headers      TEXT,
    response_body_preview TEXT,
    error_message         TEXT,
    created_at            TIMESTAMP    NOT NULL
);

CREATE INDEX idx_results_execution ON execution_results (execution_id, idx);
