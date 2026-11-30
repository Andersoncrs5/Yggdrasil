-- =====================================================================================
--  V1_1 — Social (schema.sql seção 3)
--  Módulo dono: social
-- =====================================================================================

CREATE TABLE contacts (
    owner_id         uuid          NOT NULL,
    contact_user_id  uuid          NOT NULL,
    alias            varchar(64),                       -- nome que o dono deu ao contato
    favorite         boolean       NOT NULL DEFAULT false,
    created_at       timestamptz   NOT NULL DEFAULT now(),
    updated_at       timestamptz   NOT NULL DEFAULT now(),

    CONSTRAINT pk_contacts PRIMARY KEY (owner_id, contact_user_id),
    CONSTRAINT fk_contacts_owner   FOREIGN KEY (owner_id)        REFERENCES users (id),
    CONSTRAINT fk_contacts_contact FOREIGN KEY (contact_user_id) REFERENCES users (id),
    CONSTRAINT ck_contacts_self CHECK (owner_id <> contact_user_id)
);


CREATE TABLE blocks (
    blocker_id  uuid          NOT NULL,
    blocked_id  uuid          NOT NULL,
    created_at  timestamptz   NOT NULL DEFAULT now(),

    CONSTRAINT pk_blocks PRIMARY KEY (blocker_id, blocked_id),
    CONSTRAINT fk_blocks_blocker FOREIGN KEY (blocker_id) REFERENCES users (id),
    CONSTRAINT fk_blocks_blocked FOREIGN KEY (blocked_id) REFERENCES users (id),
    CONSTRAINT ck_blocks_self CHECK (blocker_id <> blocked_id)
);


CREATE TABLE user_privacy_settings (
    user_id                   uuid          NOT NULL,
    last_seen_visibility      varchar(16)   NOT NULL DEFAULT 'EVERYONE',
    profile_photo_visibility  varchar(16)   NOT NULL DEFAULT 'EVERYONE',
    about_visibility          varchar(16)   NOT NULL DEFAULT 'EVERYONE',
    read_receipts_enabled     boolean       NOT NULL DEFAULT true,
    groups_add_policy         varchar(16)   NOT NULL DEFAULT 'EVERYONE',
    updated_at                timestamptz   NOT NULL DEFAULT now(),

    CONSTRAINT pk_user_privacy_settings PRIMARY KEY (user_id),
    CONSTRAINT fk_user_privacy_settings_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT ck_privacy_last_seen CHECK (last_seen_visibility     IN ('EVERYONE', 'CONTACTS', 'NOBODY')),
    CONSTRAINT ck_privacy_photo     CHECK (profile_photo_visibility IN ('EVERYONE', 'CONTACTS', 'NOBODY')),
    CONSTRAINT ck_privacy_about     CHECK (about_visibility         IN ('EVERYONE', 'CONTACTS', 'NOBODY')),
    CONSTRAINT ck_privacy_groups    CHECK (groups_add_policy        IN ('EVERYONE', 'CONTACTS', 'NOBODY'))
);