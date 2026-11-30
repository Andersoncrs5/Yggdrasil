-- =====================================================================================
--  V1_4 — Notificações (schema.sql seção 6)
--  Módulo dono: notification
-- =====================================================================================

CREATE TABLE notification_preferences (
    user_id              uuid          NOT NULL,
    show_preview         boolean       NOT NULL DEFAULT true,    -- mostrar o texto no push
    sound_enabled        boolean       NOT NULL DEFAULT true,
    vibration_enabled    boolean       NOT NULL DEFAULT true,
    group_notifications  boolean       NOT NULL DEFAULT true,
    mentions_override    boolean       NOT NULL DEFAULT true,    -- menções notificam mesmo em grupo silenciado
    quiet_hours_start    time,
    quiet_hours_end      time,
    timezone             varchar(64)   NOT NULL DEFAULT 'America/Sao_Paulo',
    updated_at           timestamptz   NOT NULL DEFAULT now(),

    CONSTRAINT pk_notification_preferences PRIMARY KEY (user_id),
    CONSTRAINT fk_notification_preferences_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT ck_notification_quiet_hours CHECK ((quiet_hours_start IS NULL) = (quiet_hours_end IS NULL))
);