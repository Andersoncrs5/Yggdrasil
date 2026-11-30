-- =====================================================================================
--  V1_3 — Mensagens (schema.sql seção 5)
--  Módulos donos: messaging (todas as tabelas) e media (attachments)
-- =====================================================================================

CREATE TABLE messages (
    conversation_id            uuid          NOT NULL,
    seq                        bigint        NOT NULL,
    id                         uuid          NOT NULL,
    sender_id                  uuid          NOT NULL,
    sender_device_id           uuid          NOT NULL,
    client_message_id          uuid          NOT NULL,   -- idempotência gerada pelo cliente
    kind                       varchar(16)   NOT NULL,
    body                       text,
    metadata                   jsonb         NOT NULL DEFAULT '{}'::jsonb,  -- localização, contato, url_hash do preview...
    reply_to_seq               bigint,
    forwarded_from_message_id  uuid,
    edited_at                  timestamptz,
    deleted_at                 timestamptz,               -- "apagar para todos" (tombstone)
    deleted_by                 uuid,
    created_at                 timestamptz   NOT NULL DEFAULT now(),

    CONSTRAINT pk_messages PRIMARY KEY (conversation_id, seq),
    CONSTRAINT fk_messages_conversation FOREIGN KEY (conversation_id)               REFERENCES conversations (id),
    CONSTRAINT fk_messages_sender       FOREIGN KEY (sender_id)                     REFERENCES users (id),
    CONSTRAINT fk_messages_device       FOREIGN KEY (sender_device_id)              REFERENCES devices (id),
    CONSTRAINT fk_messages_reply        FOREIGN KEY (conversation_id, reply_to_seq) REFERENCES messages (conversation_id, seq),
    CONSTRAINT ck_messages_kind CHECK (kind IN ('TEXT', 'IMAGE', 'VIDEO', 'AUDIO', 'VOICE', 'DOCUMENT',
                                                'LOCATION', 'CONTACT', 'POLL', 'SYSTEM')),
    CONSTRAINT ck_messages_seq       CHECK (seq > 0),
    CONSTRAINT ck_messages_body_size CHECK (body IS NULL OR char_length(body) <= 65536),
    CONSTRAINT ck_messages_text_body CHECK (kind <> 'TEXT' OR body IS NOT NULL),
    CONSTRAINT ck_messages_reply     CHECK (reply_to_seq IS NULL OR reply_to_seq < seq)
);

-- Índices únicos globais (transação distribuída no YugabyteDB, custo aceito pela integridade)
CREATE UNIQUE INDEX uq_messages_id     ON messages (id);
CREATE UNIQUE INDEX uq_messages_client ON messages (sender_device_id, client_message_id);


CREATE TABLE attachments (
    id               uuid          NOT NULL,
    conversation_id  uuid          NOT NULL,
    message_seq      bigint,                             -- NULL até a mensagem ser enviada
    uploader_id      uuid          NOT NULL,
    storage_key      varchar(512)  NOT NULL,
    mime_type        varchar(127)  NOT NULL,
    size_bytes       bigint        NOT NULL,
    checksum_sha256  bytea,
    width            integer,
    height           integer,
    duration_ms      integer,
    thumbnail_key    varchar(512),
    blurhash         varchar(64),
    status           varchar(16)   NOT NULL DEFAULT 'PENDING',
    created_at       timestamptz   NOT NULL DEFAULT now(),
    updated_at       timestamptz   NOT NULL DEFAULT now(),

    CONSTRAINT pk_attachments PRIMARY KEY (id),
    CONSTRAINT fk_attachments_conversation FOREIGN KEY (conversation_id)              REFERENCES conversations (id),
    CONSTRAINT fk_attachments_message      FOREIGN KEY (conversation_id, message_seq) REFERENCES messages (conversation_id, seq),
    CONSTRAINT fk_attachments_uploader     FOREIGN KEY (uploader_id)                  REFERENCES users (id),
    CONSTRAINT ck_attachments_status CHECK (status IN ('PENDING', 'UPLOADED', 'PROCESSING', 'READY', 'REJECTED')),
    CONSTRAINT ck_attachments_size   CHECK (size_bytes > 0),
    CONSTRAINT ck_attachments_dims   CHECK ((width IS NULL OR width > 0) AND (height IS NULL OR height > 0))
);

CREATE UNIQUE INDEX uq_attachments_storage_key ON attachments (storage_key);
CREATE INDEX        ix_attachments_message     ON attachments (conversation_id, message_seq);
-- Limpeza de uploads órfãos: índice parcial, fica pequeno
CREATE INDEX        ix_attachments_pending     ON attachments (created_at) WHERE status = 'PENDING';


CREATE TABLE message_reactions (
    conversation_id  uuid          NOT NULL,
    seq              bigint        NOT NULL,
    user_id          uuid          NOT NULL,
    emoji            varchar(32)   NOT NULL,
    created_at       timestamptz   NOT NULL DEFAULT now(),

    CONSTRAINT pk_message_reactions PRIMARY KEY (conversation_id, seq, user_id),   -- 1 reação por usuário
    CONSTRAINT fk_message_reactions_message FOREIGN KEY (conversation_id, seq) REFERENCES messages (conversation_id, seq),
    CONSTRAINT fk_message_reactions_user    FOREIGN KEY (user_id)              REFERENCES users (id)
);


CREATE TABLE pinned_messages (
    conversation_id  uuid          NOT NULL,
    seq              bigint        NOT NULL,
    pinned_by        uuid          NOT NULL,
    pinned_at        timestamptz   NOT NULL DEFAULT now(),
    expires_at       timestamptz,                        -- pin por 24h / 7d / 30d; NULL = permanente

    CONSTRAINT pk_pinned_messages PRIMARY KEY (conversation_id, seq),
    CONSTRAINT fk_pinned_messages_message FOREIGN KEY (conversation_id, seq) REFERENCES messages (conversation_id, seq),
    CONSTRAINT fk_pinned_messages_user    FOREIGN KEY (pinned_by)            REFERENCES users (id)
);


CREATE TABLE starred_messages (
    user_id          uuid          NOT NULL,
    conversation_id  uuid          NOT NULL,
    seq              bigint        NOT NULL,
    starred_at       timestamptz   NOT NULL DEFAULT now(),

    CONSTRAINT pk_starred_messages PRIMARY KEY (user_id, conversation_id, seq),
    CONSTRAINT fk_starred_messages_user    FOREIGN KEY (user_id)              REFERENCES users (id),
    CONSTRAINT fk_starred_messages_message FOREIGN KEY (conversation_id, seq) REFERENCES messages (conversation_id, seq)
);


CREATE TABLE message_mentions (
    user_id          uuid          NOT NULL,             -- quem foi mencionado
    conversation_id  uuid          NOT NULL,
    seq              bigint        NOT NULL,
    mentioned_by     uuid          NOT NULL,
    created_at       timestamptz   NOT NULL DEFAULT now(),

    CONSTRAINT pk_message_mentions PRIMARY KEY (user_id, conversation_id, seq),
    CONSTRAINT fk_message_mentions_user      FOREIGN KEY (user_id)              REFERENCES users (id),
    CONSTRAINT fk_message_mentions_message   FOREIGN KEY (conversation_id, seq) REFERENCES messages (conversation_id, seq),
    CONSTRAINT fk_message_mentions_mentioner FOREIGN KEY (mentioned_by)         REFERENCES users (id)
);
-- "@todos" fica em messages.metadata e não gera uma linha por membro.


CREATE TABLE link_previews (
    url_hash     bytea          NOT NULL,                -- SHA-256 da URL normalizada
    url          varchar(2048)  NOT NULL,
    title        varchar(300),
    description  varchar(1000),
    site_name    varchar(100),
    image_key    varchar(512),                           -- imagem copiada para o S3
    status       varchar(16)    NOT NULL,
    fetched_at   timestamptz    NOT NULL DEFAULT now(),
    expires_at   timestamptz    NOT NULL,

    CONSTRAINT pk_link_previews PRIMARY KEY (url_hash),
    CONSTRAINT ck_link_previews_status CHECK (status IN ('OK', 'FAILED', 'BLOCKED'))
);


CREATE TABLE scheduled_messages (
    id                 uuid          NOT NULL,
    bucket             smallint      NOT NULL,           -- hash(id) % 16; ver nota no topo
    conversation_id    uuid          NOT NULL,
    sender_id          uuid          NOT NULL,
    sender_device_id   uuid          NOT NULL,
    client_message_id  uuid          NOT NULL,
    kind               varchar(16)   NOT NULL,
    body               text,
    metadata           jsonb         NOT NULL DEFAULT '{}'::jsonb,
    send_at            timestamptz   NOT NULL,
    status             varchar(16)   NOT NULL DEFAULT 'PENDING',
    attempts           smallint      NOT NULL DEFAULT 0,
    sent_seq           bigint,                           -- seq gerado quando foi enviada
    last_error         varchar(512),
    created_at         timestamptz   NOT NULL DEFAULT now(),
    updated_at         timestamptz   NOT NULL DEFAULT now(),

    CONSTRAINT pk_scheduled_messages PRIMARY KEY (id),
    CONSTRAINT fk_scheduled_messages_conversation FOREIGN KEY (conversation_id)  REFERENCES conversations (id),
    CONSTRAINT fk_scheduled_messages_sender       FOREIGN KEY (sender_id)        REFERENCES users (id),
    CONSTRAINT fk_scheduled_messages_device       FOREIGN KEY (sender_device_id) REFERENCES devices (id),
    CONSTRAINT ck_scheduled_messages_status CHECK (status IN ('PENDING', 'SENT', 'CANCELED', 'FAILED')),
    CONSTRAINT ck_scheduled_messages_bucket CHECK (bucket BETWEEN 0 AND 15),
    CONSTRAINT ck_scheduled_messages_kind   CHECK (kind IN ('TEXT', 'IMAGE', 'VIDEO', 'AUDIO', 'VOICE', 'DOCUMENT',
                                                            'LOCATION', 'CONTACT'))
);

-- O job consulta: WHERE bucket = ? AND send_at <= now() AND status = 'PENDING'
CREATE INDEX ix_scheduled_messages_due     ON scheduled_messages (bucket, send_at) WHERE status = 'PENDING';
CREATE INDEX ix_scheduled_messages_sender  ON scheduled_messages (sender_id);
CREATE UNIQUE INDEX uq_scheduled_messages_client ON scheduled_messages (sender_device_id, client_message_id);


CREATE TABLE polls (
    id               uuid          NOT NULL,
    conversation_id  uuid          NOT NULL,
    message_seq      bigint        NOT NULL,             -- a mensagem kind = 'POLL'
    created_by       uuid          NOT NULL,
    question         varchar(300)  NOT NULL,
    allow_multiple   boolean       NOT NULL DEFAULT false,
    anonymous        boolean       NOT NULL DEFAULT false,
    closes_at        timestamptz,
    closed_at        timestamptz,
    created_at       timestamptz   NOT NULL DEFAULT now(),

    CONSTRAINT pk_polls PRIMARY KEY (id),
    CONSTRAINT fk_polls_message    FOREIGN KEY (conversation_id, message_seq) REFERENCES messages (conversation_id, seq),
    CONSTRAINT fk_polls_created_by FOREIGN KEY (created_by)                   REFERENCES users (id)
);

CREATE UNIQUE INDEX uq_polls_message ON polls (conversation_id, message_seq);


CREATE TABLE poll_options (
    poll_id    uuid          NOT NULL,
    option_no  smallint      NOT NULL,
    text       varchar(100)  NOT NULL,

    CONSTRAINT pk_poll_options PRIMARY KEY (poll_id, option_no),
    CONSTRAINT fk_poll_options_poll FOREIGN KEY (poll_id) REFERENCES polls (id) ON DELETE CASCADE,
    CONSTRAINT ck_poll_options_no CHECK (option_no BETWEEN 1 AND 12)
);


CREATE TABLE poll_votes (
    poll_id    uuid          NOT NULL,
    user_id    uuid          NOT NULL,
    option_no  smallint      NOT NULL,
    voted_at   timestamptz   NOT NULL DEFAULT now(),

    -- inclui option_no na PK para permitir múltipla escolha;
    -- a regra "uma opção só" (allow_multiple = false) é garantida pelo use case
    CONSTRAINT pk_poll_votes PRIMARY KEY (poll_id, user_id, option_no),
    CONSTRAINT fk_poll_votes_option FOREIGN KEY (poll_id, option_no) REFERENCES poll_options (poll_id, option_no) ON DELETE CASCADE,
    CONSTRAINT fk_poll_votes_user   FOREIGN KEY (user_id)            REFERENCES users (id)
);
-- Contagem de votos é feita na leitura (COUNT por option_no), sem contador desnormalizado.