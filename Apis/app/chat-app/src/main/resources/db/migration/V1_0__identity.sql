-- =====================================================================================
--  V1_0 — Identidade, autenticação e RBAC global (schema.sql seções 1 e 2)
--  Módulo dono: identity
-- =====================================================================================

-- -------------------------------------------------------------------------------------
-- 1. IDENTIDADE E AUTENTICAÇÃO
-- -------------------------------------------------------------------------------------

CREATE TABLE users (
    id                    uuid          NOT NULL,
    username              varchar(32),
    phone                 varchar(20),                -- formato E.164: +5586999999999
    email                 varchar(254),               -- normalizado em minúsculas pela aplicação
    display_name          varchar(64)   NOT NULL,
    avatar_key            varchar(512),               -- chave do objeto no S3
    bio                   varchar(256),
    status                varchar(16)   NOT NULL DEFAULT 'ACTIVE',
    webauthn_user_handle  bytea,                      -- user handle opaco do WebAuthn (64 bytes aleatórios)
    last_seen_at          timestamptz,                -- gravado ao desconectar; tempo real fica no Dragonfly
    created_at            timestamptz   NOT NULL DEFAULT now(),
    updated_at            timestamptz   NOT NULL DEFAULT now(),
    deleted_at            timestamptz,
    version               bigint        NOT NULL DEFAULT 0,   -- optimistic locking

    CONSTRAINT pk_users PRIMARY KEY (id),
    CONSTRAINT ck_users_status   CHECK (status IN ('ACTIVE', 'SUSPENDED', 'BANNED', 'DELETED')),
    CONSTRAINT ck_users_contact  CHECK (phone IS NOT NULL OR email IS NOT NULL),
    CONSTRAINT ck_users_username CHECK (username IS NULL OR username ~ '^[a-z0-9_]{5,32}$'),
    CONSTRAINT ck_users_phone    CHECK (phone IS NULL OR phone ~ '^\+[1-9][0-9]{7,14}$'),
    CONSTRAINT ck_users_email    CHECK (email IS NULL OR email = lower(email))
);

CREATE UNIQUE INDEX uq_users_username        ON users (username)             WHERE username IS NOT NULL;
CREATE UNIQUE INDEX uq_users_phone           ON users (phone)                WHERE phone IS NOT NULL;
CREATE UNIQUE INDEX uq_users_email           ON users (email)                WHERE email IS NOT NULL;
CREATE UNIQUE INDEX uq_users_webauthn_handle ON users (webauthn_user_handle) WHERE webauthn_user_handle IS NOT NULL;


CREATE TABLE devices (
    id             uuid          NOT NULL,
    user_id        uuid          NOT NULL,
    platform       varchar(16)   NOT NULL,
    name           varchar(64),                       -- "Chrome no Linux", "Galaxy A54"
    push_provider  varchar(16),
    push_token     varchar(512),
    app_version    varchar(32),
    last_seen_at   timestamptz,
    created_at     timestamptz   NOT NULL DEFAULT now(),
    revoked_at     timestamptz,

    CONSTRAINT pk_devices PRIMARY KEY (id),
    CONSTRAINT fk_devices_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT ck_devices_platform      CHECK (platform IN ('WEB', 'ANDROID', 'IOS', 'DESKTOP')),
    CONSTRAINT ck_devices_push_provider CHECK (push_provider IS NULL OR push_provider IN ('FCM', 'APNS', 'WEB_PUSH')),
    CONSTRAINT ck_devices_push_pair     CHECK ((push_provider IS NULL) = (push_token IS NULL))
);

CREATE INDEX ix_devices_user ON devices (user_id);


CREATE TABLE refresh_tokens (
    id              uuid          NOT NULL,
    user_id         uuid          NOT NULL,
    device_id       uuid          NOT NULL,
    family_id       uuid          NOT NULL,           -- todos os tokens de uma mesma cadeia de rotação
    token_hash      bytea         NOT NULL,           -- SHA-256 do token; o token em si nunca é salvo
    issued_at       timestamptz   NOT NULL DEFAULT now(),
    expires_at      timestamptz   NOT NULL,
    rotated_at      timestamptz,
    replaced_by     uuid,
    revoked_at      timestamptz,
    revoked_reason  varchar(32),

    CONSTRAINT pk_refresh_tokens PRIMARY KEY (id),
    CONSTRAINT fk_refresh_tokens_user   FOREIGN KEY (user_id)   REFERENCES users (id),
    CONSTRAINT fk_refresh_tokens_device FOREIGN KEY (device_id) REFERENCES devices (id),
    CONSTRAINT ck_refresh_tokens_reason CHECK (
        revoked_reason IS NULL OR
        revoked_reason IN ('LOGOUT', 'REUSE_DETECTED', 'DEVICE_REVOKED', 'ADMIN', 'PASSWORD_CHANGE')
    ),
    CONSTRAINT ck_refresh_tokens_expiry CHECK (expires_at > issued_at)
);

CREATE UNIQUE INDEX uq_refresh_tokens_hash   ON refresh_tokens (token_hash);
CREATE INDEX        ix_refresh_tokens_family ON refresh_tokens (family_id);
CREATE INDEX        ix_refresh_tokens_device ON refresh_tokens (device_id);


CREATE TABLE webauthn_credentials (
    credential_id                 bytea         NOT NULL,
    user_id                       uuid          NOT NULL,
    public_key_cose               bytea         NOT NULL,
    sign_count                    bigint        NOT NULL DEFAULT 0,
    aaguid                        uuid,
    attestation_format            varchar(32),
    attestation_object            bytea,
    attestation_client_data_json  bytea,
    transports                    varchar(128),        -- ex.: 'internal,hybrid'
    uv_initialized                boolean       NOT NULL DEFAULT false,
    backup_eligible               boolean       NOT NULL DEFAULT false,
    backup_state                  boolean       NOT NULL DEFAULT false,
    label                         varchar(64),         -- "iPhone do Anderson"
    created_at                    timestamptz   NOT NULL DEFAULT now(),
    last_used_at                  timestamptz,

    CONSTRAINT pk_webauthn_credentials PRIMARY KEY (credential_id),
    CONSTRAINT fk_webauthn_credentials_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT ck_webauthn_sign_count CHECK (sign_count >= 0)
);

CREATE INDEX ix_webauthn_credentials_user ON webauthn_credentials (user_id);


-- -------------------------------------------------------------------------------------
-- 2. RBAC GLOBAL
-- -------------------------------------------------------------------------------------

CREATE TABLE roles (
    code         varchar(32)   NOT NULL,              -- 'USER', 'MODERATOR', 'ADMIN'
    description  varchar(256),
    created_at   timestamptz   NOT NULL DEFAULT now(),

    CONSTRAINT pk_roles PRIMARY KEY (code),
    CONSTRAINT ck_roles_code CHECK (code ~ '^[A-Z][A-Z_]{1,31}$')
);


CREATE TABLE permissions (
    code         varchar(64)   NOT NULL,              -- 'report:review', 'user:ban'
    description  varchar(256),
    created_at   timestamptz   NOT NULL DEFAULT now(),

    CONSTRAINT pk_permissions PRIMARY KEY (code),
    CONSTRAINT ck_permissions_code CHECK (code ~ '^[a-z]+(:[a-z_]+){1,2}$')
);


CREATE TABLE role_permissions (
    role_code        varchar(32)  NOT NULL,
    permission_code  varchar(64)  NOT NULL,

    CONSTRAINT pk_role_permissions PRIMARY KEY (role_code, permission_code),
    CONSTRAINT fk_role_permissions_role       FOREIGN KEY (role_code)       REFERENCES roles (code)       ON DELETE CASCADE,
    CONSTRAINT fk_role_permissions_permission FOREIGN KEY (permission_code) REFERENCES permissions (code) ON DELETE CASCADE
);


CREATE TABLE user_roles (
    user_id     uuid          NOT NULL,
    role_code   varchar(32)   NOT NULL,
    granted_by  uuid,                                  -- NULL = sistema (ex.: USER no cadastro)
    granted_at  timestamptz   NOT NULL DEFAULT now(),

    CONSTRAINT pk_user_roles PRIMARY KEY (user_id, role_code),
    CONSTRAINT fk_user_roles_user       FOREIGN KEY (user_id)    REFERENCES users (id),
    CONSTRAINT fk_user_roles_role       FOREIGN KEY (role_code)  REFERENCES roles (code),
    CONSTRAINT fk_user_roles_granted_by FOREIGN KEY (granted_by) REFERENCES users (id)
);