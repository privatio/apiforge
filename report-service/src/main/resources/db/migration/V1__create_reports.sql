CREATE TABLE reports (
    execution_id      VARCHAR(100) PRIMARY KEY,
    campaign_name     VARCHAR(255) NOT NULL,
    total_requests    INTEGER      NOT NULL,
    success_count     INTEGER      NOT NULL,
    failure_count     INTEGER      NOT NULL,
    total_duration_ms BIGINT       NOT NULL,
    status            VARCHAR(20)  NOT NULL,
    archived_at       TIMESTAMP    NOT NULL
);

CREATE INDEX idx_reports_archived_at ON reports (archived_at DESC);
