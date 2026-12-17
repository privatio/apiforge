CREATE TABLE collections (
    id          UUID PRIMARY KEY,
    name        VARCHAR(255)  NOT NULL,
    description VARCHAR(2000),
    created_at  TIMESTAMP     NOT NULL
);
CREATE UNIQUE INDEX uq_collections_name ON collections (LOWER(name));

CREATE TABLE saved_requests (
    id            UUID PRIMARY KEY,
    collection_id UUID          NOT NULL REFERENCES collections (id) ON DELETE CASCADE,
    name          VARCHAR(255)  NOT NULL,
    kind          VARCHAR(10)   NOT NULL,
    method        VARCHAR(10)   NOT NULL,
    url           VARCHAR(2000) NOT NULL,
    headers       JSONB,
    body          TEXT,
    soap_action   VARCHAR(500),
    timeout_ms    INTEGER,
    position      INTEGER       NOT NULL,
    created_at    TIMESTAMP     NOT NULL
);
CREATE INDEX idx_saved_requests_collection ON saved_requests (collection_id, position);

CREATE TABLE environments (
    id         UUID PRIMARY KEY,
    name       VARCHAR(255) NOT NULL,
    variables  JSONB,
    created_at TIMESTAMP    NOT NULL
);
CREATE UNIQUE INDEX uq_environments_name ON environments (LOWER(name));

-- References to executions (results themselves live in the Runner database)
CREATE TABLE runs (
    id                UUID PRIMARY KEY,
    collection_id     UUID         NOT NULL,
    environment_id    UUID,
    campaign_name     VARCHAR(512) NOT NULL,
    status            VARCHAR(20)  NOT NULL,
    planned           INTEGER      NOT NULL,
    completed         INTEGER      NOT NULL,
    success_count     INTEGER      NOT NULL,
    failure_count     INTEGER      NOT NULL,
    total_duration_ms BIGINT       NOT NULL,
    error             VARCHAR(1000),
    started_at        TIMESTAMP    NOT NULL,
    completed_at      TIMESTAMP
);

-- Report submissions to the Report Service (PENDING until archived)
CREATE TABLE report_submissions (
    execution_id      VARCHAR(100) PRIMARY KEY,
    campaign_name     VARCHAR(512) NOT NULL,
    total_requests    INTEGER      NOT NULL,
    success_count     INTEGER      NOT NULL,
    failure_count     INTEGER      NOT NULL,
    total_duration_ms BIGINT       NOT NULL,
    report_status     VARCHAR(20)  NOT NULL,
    status            VARCHAR(20)  NOT NULL,
    attempts          INTEGER      NOT NULL,
    last_error        VARCHAR(1000),
    created_at        TIMESTAMP    NOT NULL,
    submitted_at      TIMESTAMP,
    next_attempt_at   TIMESTAMP    NOT NULL
);
CREATE INDEX idx_report_submissions_pending ON report_submissions (status, next_attempt_at);
