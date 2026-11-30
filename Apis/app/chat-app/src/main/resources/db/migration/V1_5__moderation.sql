-- =====================================================================================
--  V1_5 — Moderação e auditoria (schema.sql seção 7)
--  Módulo dono: moderation
-- =====================================================================================

CREATE TABLE reports (
    id                uuid          NOT NULL,
    reporter_id       uuid          NOT NULL,
    target_type       varchar(16)   NOT NULL,
    target_user_id    uuid,
    conversation_id   uuid,
    message_seq       bigint,
    reason            varchar(32)   NOT NULL,
    details           varchar(1000),
    evidence          jsonb         NOT NULL DEFAULT '{}'::jsonb,  -- cópia do conteúdo no momento da denúncia
    status            varchar(16)   NOT NULL DEFAULT 'OPEN',
    assigned_to       uuid,
    resolution_note   varchar(1000),
    created_at        timestamptz   NOT NULL DEFAULT now(),
    resolved_at       timestamptz,
    resolved_by       uuid,

    CONSTRAINT pk_reports PRIMARY KEY (id),
    CONSTRAINT fk_reports_reporter     FOREIGN KEY (reporter_id)    REFERENCES users (id),
    CONSTRAINT fk_reports_target_user  FOREIGN KEY (target_user_id) REFERENCES users (id),
    CONSTRAINT fk_reports_conversation FOREIGN KEY (conversation_id) REFERENCES conversations (id),
    CONSTRAINT fk_reports_assigned_to  FOREIGN KEY (assigned_to)    REFERENCES users (id),
    CONSTRAINT fk_reports_resolved_by  FOREIGN KEY (resolved_by)    REFERENCES users (id),
    CONSTRAINT ck_reports_target_type CHECK (target_type IN ('USER', 'MESSAGE', 'CONVERSATION')),
    CONSTRAINT ck_reports_reason      CHECK (reason IN ('SPAM', 'HARASSMENT', 'HATE', 'VIOLENCE', 'SEXUAL_CONTENT',
                                                        'SCAM', 'IMPERSONATION', 'ILLEGAL', 'OTHER')),
    CONSTRAINT ck_reports_status      CHECK (status IN ('OPEN', 'IN_REVIEW', 'RESOLVED', 'DISMISSED')),
    CONSTRAINT ck_reports_target CHECK (
        (target_type = 'USER'         AND target_user_id  IS NOT NULL) OR
        (target_type = 'MESSAGE'      AND conversation_id IS NOT NULL AND message_seq IS NOT NULL) OR
        (target_type = 'CONVERSATION' AND conversation_id IS NOT NULL)
    )
);

CREATE INDEX ix_reports_open        ON reports (created_at) WHERE status IN ('OPEN', 'IN_REVIEW');
CREATE INDEX ix_reports_target_user ON reports (target_user_id) WHERE target_user_id IS NOT NULL;


CREATE TABLE moderation_actions (
    id               uuid          NOT NULL,
    target_user_id   uuid          NOT NULL,
    action           varchar(32)   NOT NULL,
    reason           varchar(1000) NOT NULL,
    report_id        uuid,
    conversation_id  uuid,                               -- quando a ação é sobre conteúdo de uma conversa
    message_seq      bigint,
    actor_id         uuid          NOT NULL,
    starts_at        timestamptz   NOT NULL DEFAULT now(),
    expires_at       timestamptz,                        -- NULL = permanente
    revoked_at       timestamptz,
    revoked_by       uuid,
    created_at       timestamptz   NOT NULL DEFAULT now(),

    CONSTRAINT pk_moderation_actions PRIMARY KEY (id),
    CONSTRAINT fk_moderation_actions_target       FOREIGN KEY (target_user_id)  REFERENCES users (id),
    CONSTRAINT fk_moderation_actions_report       FOREIGN KEY (report_id)       REFERENCES reports (id),
    CONSTRAINT fk_moderation_actions_conversation FOREIGN KEY (conversation_id) REFERENCES conversations (id),
    CONSTRAINT fk_moderation_actions_actor        FOREIGN KEY (actor_id)        REFERENCES users (id),
    CONSTRAINT fk_moderation_actions_revoked_by   FOREIGN KEY (revoked_by)      REFERENCES users (id),
    CONSTRAINT ck_moderation_actions_action CHECK (action IN ('WARN', 'MUTE', 'SUSPEND', 'BAN', 'UNBAN',
                                                              'DELETE_MESSAGE', 'DELETE_CONVERSATION')),
    CONSTRAINT ck_moderation_actions_period CHECK (expires_at IS NULL OR expires_at > starts_at)
);

CREATE INDEX ix_moderation_actions_target ON moderation_actions (target_user_id);


CREATE TABLE audit_log (
    actor_id       uuid          NOT NULL,              -- quem executou (admin, moderador ou o próprio usuário)
    occurred_at    timestamptz   NOT NULL DEFAULT now(),
    id             uuid          NOT NULL,
    action         varchar(64)   NOT NULL,              -- 'role.assigned', 'user.suspended', 'report.resolved'
    resource_type  varchar(32)   NOT NULL,
    resource_id    varchar(64)   NOT NULL,
    ip             inet,
    user_agent     varchar(512),
    trace_id       varchar(32),
    details        jsonb         NOT NULL DEFAULT '{}'::jsonb,

    CONSTRAINT pk_audit_log PRIMARY KEY (actor_id, occurred_at, id)
);
-- Sem FKs de propósito: o log de auditoria precisa sobreviver a exclusões/anonimização (LGPD).

CREATE INDEX ix_audit_log_resource ON audit_log (resource_type, resource_id);