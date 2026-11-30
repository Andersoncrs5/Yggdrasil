CREATE TABLE conversations (
    id                          uuid          NOT NULL,
    type                        varchar(16)   NOT NULL,
    title                       varchar(100),
    description                 varchar(512),
    avatar_key                  varchar(512),
    created_by                  uuid          NOT NULL,
    last_seq                    bigint        NOT NULL DEFAULT 0,
    last_message_at             timestamptz,
    only_admins_can_send        boolean       NOT NULL DEFAULT false,
    only_admins_can_edit_info   boolean       NOT NULL DEFAULT false,
    settings                    jsonb         NOT NULL DEFAULT '{}'::jsonb,
    created_at                  timestamptz   NOT NULL DEFAULT now(),
    updated_at                  timestamptz   NOT NULL DEFAULT now(),
    deleted_at                  timestamptz,
    version                     bigint        NOT NULL DEFAULT 0,

    CONSTRAINT pk_conversations PRIMARY KEY (id),
    CONSTRAINT fk_conversations_created_by FOREIGN KEY (created_by) REFERENCES users (id),
    CONSTRAINT ck_conversations_type     CHECK (type IN ('DIRECT', 'GROUP', 'CHANNEL')),
    CONSTRAINT ck_conversations_last_seq CHECK (last_seq >= 0),
    CONSTRAINT ck_conversations_title    CHECK (type = 'DIRECT' OR title IS NOT NULL)
);


CREATE TABLE conversation_members (
    conversation_id      uuid          NOT NULL,
    user_id              uuid          NOT NULL,
    role                 varchar(16)   NOT NULL DEFAULT 'MEMBER',
    added_by             uuid,
    joined_at            timestamptz   NOT NULL DEFAULT now(),
    left_at              timestamptz,
    last_delivered_seq   bigint        NOT NULL DEFAULT 0,
    last_read_seq        bigint        NOT NULL DEFAULT 0,
    cleared_up_to_seq    bigint        NOT NULL DEFAULT 0,
    notification_level   varchar(16)   NOT NULL DEFAULT 'ALL',
    muted_until          timestamptz,
    archived             boolean       NOT NULL DEFAULT false,
    pinned_at            timestamptz,

    CONSTRAINT pk_conversation_members PRIMARY KEY (conversation_id, user_id),
    CONSTRAINT fk_members_conversation FOREIGN KEY (conversation_id) REFERENCES conversations (id),
    CONSTRAINT fk_members_user         FOREIGN KEY (user_id)         REFERENCES users (id),
    CONSTRAINT fk_members_added_by     FOREIGN KEY (added_by)        REFERENCES users (id),
    CONSTRAINT ck_members_role         CHECK (role IN ('OWNER', 'ADMIN', 'MEMBER', 'SUBSCRIBER')),
    CONSTRAINT ck_members_notification CHECK (notification_level IN ('ALL', 'MENTIONS', 'NONE')),
    CONSTRAINT ck_members_watermarks   CHECK (last_read_seq >= 0 AND last_read_seq <= last_delivered_seq),
    CONSTRAINT ck_members_cleared      CHECK (cleared_up_to_seq >= 0)
);

CREATE INDEX ix_members_user_active
    ON conversation_members (user_id)
    INCLUDE (archived, pinned_at, last_read_seq, muted_until)
    WHERE left_at IS NULL;


CREATE TABLE direct_pairs (
    user_low         uuid  NOT NULL,
    user_high        uuid  NOT NULL,
    conversation_id  uuid  NOT NULL,

    CONSTRAINT pk_direct_pairs PRIMARY KEY (user_low, user_high),
    CONSTRAINT fk_direct_pairs_low          FOREIGN KEY (user_low)        REFERENCES users (id),
    CONSTRAINT fk_direct_pairs_high         FOREIGN KEY (user_high)       REFERENCES users (id),
    CONSTRAINT fk_direct_pairs_conversation FOREIGN KEY (conversation_id) REFERENCES conversations (id),
    CONSTRAINT ck_direct_pairs_order CHECK (user_low < user_high)
);

CREATE UNIQUE INDEX uq_direct_pairs_conversation ON direct_pairs (conversation_id);


CREATE TABLE group_invites (
    code             varchar(32)   NOT NULL,
    conversation_id  uuid          NOT NULL,
    created_by       uuid          NOT NULL,
    max_uses         integer,
    use_count        integer       NOT NULL DEFAULT 0,
    expires_at       timestamptz,
    revoked_at       timestamptz,
    created_at       timestamptz   NOT NULL DEFAULT now(),

    CONSTRAINT pk_group_invites PRIMARY KEY (code),
    CONSTRAINT fk_group_invites_conversation FOREIGN KEY (conversation_id) REFERENCES conversations (id),
    CONSTRAINT fk_group_invites_created_by   FOREIGN KEY (created_by)      REFERENCES users (id),
    CONSTRAINT ck_group_invites_uses CHECK (use_count >= 0 AND (max_uses IS NULL OR (max_uses > 0 AND use_count <= max_uses)))
);

CREATE INDEX ix_group_invites_conversation ON group_invites (conversation_id);


CREATE TABLE conversation_bans (
    conversation_id  uuid          NOT NULL,
    user_id          uuid          NOT NULL,
    banned_by        uuid          NOT NULL,
    reason           varchar(256),
    banned_at        timestamptz   NOT NULL DEFAULT now(),

    CONSTRAINT pk_conversation_bans PRIMARY KEY (conversation_id, user_id),
    CONSTRAINT fk_conversation_bans_conversation FOREIGN KEY (conversation_id) REFERENCES conversations (id),
    CONSTRAINT fk_conversation_bans_user         FOREIGN KEY (user_id)         REFERENCES users (id),
    CONSTRAINT fk_conversation_bans_banned_by    FOREIGN KEY (banned_by)       REFERENCES users (id)
);