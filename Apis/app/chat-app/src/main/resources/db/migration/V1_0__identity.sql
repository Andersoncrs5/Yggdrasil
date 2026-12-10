CREATE EXTENSION IF NOT EXISTS pgcrypto;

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
    name           varchar(64),
    push_provider  varchar(16),
    push_token     varchar(512),
    app_version    varchar(32),
    last_seen_at   timestamptz,
    revoked_at     timestamptz,
    created_at     timestamptz   NOT NULL DEFAULT now(),
    updated_at     timestamptz   NOT NULL DEFAULT now(),
    deleted_at     timestamptz,
    version        bigint        NOT NULL DEFAULT 0,

    CONSTRAINT pk_devices PRIMARY KEY (id),
    CONSTRAINT fk_devices_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT ck_devices_platform      CHECK (platform IN ('WEB', 'ANDROID', 'IOS', 'DESKTOP')),
    CONSTRAINT ck_devices_push_provider CHECK (push_provider IS NULL OR push_provider IN ('FCM', 'APNS', 'WEB_PUSH')),
    CONSTRAINT ck_devices_push_pair     CHECK ((push_provider IS NULL) = (push_token IS NULL))
);

CREATE INDEX ix_devices_user ON devices (user_id);


CREATE TABLE refresh_tokens (
    id                 uuid          NOT NULL,
    user_id            uuid          NOT NULL,
    device_id          uuid          NOT NULL,
    family_id          uuid          NOT NULL,
    token_hash         bytea         NOT NULL,
    issued_at          timestamptz   NOT NULL DEFAULT now(),
    expires_at         timestamptz   NOT NULL,
    family_expires_at  timestamptz   NOT NULL,
    rotated_at         timestamptz,
    replaced_by        uuid,
    revoked_at         timestamptz,
    revoked_reason     varchar(32),
    created_at         timestamptz   NOT NULL DEFAULT now(),
    updated_at         timestamptz   NOT NULL DEFAULT now(),
    deleted_at         timestamptz,
    version            bigint        NOT NULL DEFAULT 0,

    CONSTRAINT pk_refresh_tokens PRIMARY KEY (id),
    CONSTRAINT fk_refresh_tokens_user   FOREIGN KEY (user_id)   REFERENCES users (id),
    CONSTRAINT fk_refresh_tokens_device FOREIGN KEY (device_id) REFERENCES devices (id),
    CONSTRAINT ck_refresh_tokens_reason CHECK (
        revoked_reason IS NULL OR
        revoked_reason IN ('LOGOUT', 'REUSE_DETECTED', 'DEVICE_REVOKED', 'ADMIN', 'PASSWORD_CHANGE')
    ),
    CONSTRAINT ck_refresh_tokens_expiry        CHECK (expires_at > issued_at),
    CONSTRAINT ck_refresh_tokens_family_expiry CHECK (expires_at <= family_expires_at)
);

CREATE UNIQUE INDEX uq_refresh_tokens_hash   ON refresh_tokens (token_hash);
CREATE INDEX        ix_refresh_tokens_family ON refresh_tokens (family_id);
CREATE INDEX        ix_refresh_tokens_device ON refresh_tokens (device_id);


CREATE TABLE webauthn_credentials (
    id                            uuid          NOT NULL,
    credential_id                 bytea         NOT NULL,
    user_id                       uuid          NOT NULL,
    registered_device_id          uuid,
    public_key_cose               bytea         NOT NULL,
    sign_count                    bigint        NOT NULL DEFAULT 0,
    aaguid                        uuid,
    attestation_format            varchar(32),
    attestation_object            bytea,
    attestation_client_data_json  bytea,
    transports                    varchar(128),
    authenticator_attachment      varchar(16),
    discoverable                  boolean,
    uv_initialized                boolean       NOT NULL DEFAULT false,
    backup_eligible               boolean       NOT NULL DEFAULT false,
    backup_state                  boolean       NOT NULL DEFAULT false,
    label                         varchar(64),
    last_used_at                  timestamptz,
    revoked_reason                varchar(32),
    created_at                    timestamptz   NOT NULL DEFAULT now(),
    updated_at                    timestamptz   NOT NULL DEFAULT now(),
    deleted_at                    timestamptz,
    version                       bigint        NOT NULL DEFAULT 0,

    CONSTRAINT pk_webauthn_credentials PRIMARY KEY (id),
    CONSTRAINT uq_webauthn_credentials_credential_id UNIQUE (credential_id),
    CONSTRAINT fk_webauthn_credentials_user   FOREIGN KEY (user_id)              REFERENCES users (id),
    CONSTRAINT fk_webauthn_credentials_device FOREIGN KEY (registered_device_id) REFERENCES devices (id),
    CONSTRAINT ck_webauthn_sign_count CHECK (sign_count >= 0),
    CONSTRAINT ck_webauthn_backup_consistency CHECK (NOT backup_state OR backup_eligible),
    CONSTRAINT ck_webauthn_authenticator_attachment CHECK (
        authenticator_attachment IS NULL OR
        authenticator_attachment IN ('platform', 'cross-platform')
    ),
    CONSTRAINT ck_webauthn_revoked_reason CHECK (
        revoked_reason IS NULL OR
        revoked_reason IN ('USER_REMOVED', 'ADMIN', 'COMPROMISED', 'ACCOUNT_DELETED')
    ),
    CONSTRAINT ck_webauthn_label_not_blank CHECK (label IS NULL OR length(btrim(label)) > 0)
);

CREATE INDEX ix_webauthn_credentials_user ON webauthn_credentials (user_id);


-- -------------------------------------------------------------------------------------
-- 2. RBAC GLOBAL
-- -------------------------------------------------------------------------------------

CREATE TABLE roles (
    id             uuid          NOT NULL DEFAULT gen_random_uuid(),
    code           varchar(32)   NOT NULL,
    name           varchar(64)   NOT NULL,
    description    varchar(256),
    display_order  integer       NOT NULL DEFAULT 0,
    is_active      BOOLEAN NOT NULL DEFAULT TRUE,
    is_system      boolean       NOT NULL DEFAULT false,
    icon_key       varchar(32),
    color_key      varchar(32),
    created_by     uuid,
    created_at     timestamptz   NOT NULL DEFAULT now(),
    updated_at     timestamptz   NOT NULL DEFAULT now(),
    deleted_at     timestamptz,
    version        bigint        NOT NULL DEFAULT 0,

    CONSTRAINT pk_roles PRIMARY KEY (id),
    CONSTRAINT uq_roles_code UNIQUE (code),
    CONSTRAINT ck_roles_code CHECK (code ~ '^[A-Z][A-Z_]{1,31}$'),
    CONSTRAINT fk_roles_created_by FOREIGN KEY (created_by) REFERENCES users (id),
    CONSTRAINT ck_roles_display_order CHECK (display_order >= 0),
    CONSTRAINT ck_roles_icon_key CHECK (icon_key IS NULL OR icon_key ~ '^[a-z][a-z0-9-]{0,63}$')

);

CREATE INDEX ix_roles_listing ON roles (display_order ASC, code ASC) WHERE deleted_at IS NULL;
CREATE INDEX ix_roles_created_by ON roles (created_by) WHERE created_by IS NOT NULL;

CREATE TABLE permissions (
    id             uuid          NOT NULL DEFAULT gen_random_uuid(),
    code           varchar(64)   NOT NULL,
    name           varchar(64)   NOT NULL,
    resource       varchar(32)   NOT NULL,
    action         varchar(32)   NOT NULL,
    color_key      varchar(32),
    description    varchar(256),
    display_order  integer       NOT NULL DEFAULT 0,
    is_system      boolean       NOT NULL DEFAULT false,
    is_active      boolean       NOT NULL DEFAULT true,
    created_by     uuid,
    created_at     timestamptz   NOT NULL DEFAULT now(),
    updated_at     timestamptz   NOT NULL DEFAULT now(),
    deleted_at     timestamptz,
    version        bigint        NOT NULL DEFAULT 0,

    CONSTRAINT pk_permissions PRIMARY KEY (id),
    CONSTRAINT uq_permissions_code UNIQUE (code),
    CONSTRAINT fk_permissions_created_by FOREIGN KEY (created_by) REFERENCES users (id),
    CONSTRAINT ck_permissions_code CHECK (code ~ '^[a-z]+(:[a-z_]+){1,2}$'),
    CONSTRAINT ck_permissions_display_order CHECK (display_order >= 0)
);

CREATE INDEX ix_permissions_resource_action ON permissions (resource, action) WHERE deleted_at IS NULL;
CREATE INDEX ix_permissions_display_order ON permissions (display_order, id) WHERE deleted_at IS NULL AND is_active = TRUE;
CREATE INDEX ix_permissions_created_by ON permissions (created_by) WHERE created_by IS NOT NULL;

CREATE TABLE role_permissions (
    id               uuid          NOT NULL DEFAULT gen_random_uuid(),
    role_code        varchar(32)   NOT NULL,
    permission_code  varchar(64)   NOT NULL,
    created_at       timestamptz   NOT NULL DEFAULT now(),
    updated_at       timestamptz   NOT NULL DEFAULT now(),
    deleted_at       timestamptz,
    version          bigint        NOT NULL DEFAULT 0,

    CONSTRAINT pk_role_permissions PRIMARY KEY (id),
    CONSTRAINT fk_role_permissions_role       FOREIGN KEY (role_code)       REFERENCES roles (code)       ON DELETE CASCADE,
    CONSTRAINT fk_role_permissions_permission FOREIGN KEY (permission_code) REFERENCES permissions (code) ON DELETE CASCADE
);

CREATE UNIQUE INDEX uq_role_permissions_pair ON role_permissions (role_code, permission_code) WHERE deleted_at IS NULL;
CREATE INDEX ix_role_permissions_permission ON role_permissions (permission_code) WHERE deleted_at IS NULL;

CREATE TABLE user_roles (
    id          uuid          NOT NULL,
    user_id     uuid          NOT NULL,
    role_code   varchar(32)   NOT NULL,
    granted_by  uuid,
    granted_at  timestamptz   NOT NULL DEFAULT now(),
    created_at  timestamptz   NOT NULL DEFAULT now(),
    updated_at  timestamptz   NOT NULL DEFAULT now(),
    deleted_at  timestamptz,
    version     bigint        NOT NULL DEFAULT 0,

    CONSTRAINT pk_user_roles PRIMARY KEY (id),
    CONSTRAINT fk_user_roles_user       FOREIGN KEY (user_id)    REFERENCES users (id),
    CONSTRAINT fk_user_roles_role       FOREIGN KEY (role_code)  REFERENCES roles (code),
    CONSTRAINT fk_user_roles_granted_by FOREIGN KEY (granted_by) REFERENCES users (id)
);

CREATE UNIQUE INDEX uq_user_roles_pair ON user_roles (user_id, role_code) WHERE deleted_at IS NULL;
CREATE INDEX ix_user_roles_role ON user_roles (role_code) WHERE deleted_at IS NULL;
CREATE INDEX ix_user_roles_granted_by ON user_roles (granted_by) WHERE granted_by IS NOT NULL;