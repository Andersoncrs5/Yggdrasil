-- =====================================================================================
--  V1_6 — Plataforma: idempotência, outbox, inbox e ShedLock (schema.sql seção 8)
--  Dono: shared (código técnico compartilhado)
-- =====================================================================================

CREATE TABLE idempotency_keys (
    user_id          uuid          NOT NULL,
    idempotency_key  varchar(128)  NOT NULL,            -- header Idempotency-Key
    request_method   varchar(8)    NOT NULL,
    request_path     varchar(512)  NOT NULL,
    request_hash     bytea         NOT NULL,            -- SHA-256 do corpo; mesma chave com corpo diferente = 422
    status           varchar(16)   NOT NULL DEFAULT 'IN_PROGRESS',
    response_status  smallint,
    response_body    jsonb,
    created_at       timestamptz   NOT NULL DEFAULT now(),
    expires_at       timestamptz   NOT NULL,

    CONSTRAINT pk_idempotency_keys PRIMARY KEY (user_id, idempotency_key),
    CONSTRAINT ck_idempotency_status CHECK (status IN ('IN_PROGRESS', 'COMPLETED'))
);

CREATE INDEX ix_idempotency_keys_expires ON idempotency_keys (expires_at);


CREATE TABLE outbox (
    id              uuid          NOT NULL,             -- UUID v7, também é o eventId
    aggregate_type  varchar(64)   NOT NULL,             -- 'message', 'conversation', 'user' → define o tópico
    aggregate_id    varchar(64)   NOT NULL,             -- chave de partição no Kafka
    event_type      varchar(64)   NOT NULL,             -- 'MessageCreated', 'MemberAdded'...
    schema_version  integer       NOT NULL DEFAULT 1,
    payload         jsonb         NOT NULL,
    traceparent     varchar(64),
    created_at      timestamptz   NOT NULL DEFAULT now(),

    CONSTRAINT pk_outbox PRIMARY KEY (id)
);
-- Lido pelo CDC do YugabyteDB; o índice abaixo serve apenas ao job de limpeza (ShedLock)
CREATE INDEX ix_outbox_created_at ON outbox (created_at);


CREATE TABLE inbox (
    consumer      varchar(64)   NOT NULL,               -- 'push-worker', 'media-worker'...
    event_id      uuid          NOT NULL,
    processed_at  timestamptz   NOT NULL DEFAULT now(),

    CONSTRAINT pk_inbox PRIMARY KEY (consumer, event_id)
);

CREATE INDEX ix_inbox_processed_at ON inbox (processed_at);


-- Esquema padrão do ShedLock (JdbcTemplateLockProvider)
CREATE TABLE shedlock (
    name        varchar(64)   NOT NULL,
    lock_until  timestamp(3)  NOT NULL,
    locked_at   timestamp(3)  NOT NULL,
    locked_by   varchar(255)  NOT NULL,

    CONSTRAINT pk_shedlock PRIMARY KEY (name)
);