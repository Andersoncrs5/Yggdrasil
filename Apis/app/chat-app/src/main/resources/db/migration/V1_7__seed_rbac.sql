INSERT INTO roles (code, name, description, display_order, is_system) VALUES
    ('USER',      'Usuário',       'Permissões básicas de qualquer conta',        0, true),
    ('MODERATOR', 'Moderador',     'Analisa denúncias e aplica ações de moderação', 1, true),
    ('ADMIN',     'Administrador', 'Acesso total à administração da plataforma',   2, true);

INSERT INTO permissions (code, description) VALUES
    ('user:read:any',             'Ver dados de qualquer usuário'),
    ('user:suspend',              'Suspender usuários'),
    ('user:ban',                  'Banir usuários'),
    ('message:delete:any',        'Apagar qualquer mensagem'),
    ('conversation:delete:any',   'Apagar qualquer conversa ou grupo'),
    ('report:read',               'Listar denúncias'),
    ('report:review',             'Assumir e resolver denúncias'),
    ('moderation:action',         'Aplicar ações de moderação'),
    ('moderation:revoke',         'Revogar ações de moderação'),
    ('audit:read',                'Consultar o log de auditoria'),
    ('role:assign',               'Atribuir e remover papéis');

INSERT INTO role_permissions (role_code, permission_code) VALUES
    ('MODERATOR', 'user:read:any'),
    ('MODERATOR', 'user:suspend'),
    ('MODERATOR', 'message:delete:any'),
    ('MODERATOR', 'report:read'),
    ('MODERATOR', 'report:review'),
    ('MODERATOR', 'moderation:action'),
    ('ADMIN',     'user:read:any'),
    ('ADMIN',     'user:suspend'),
    ('ADMIN',     'user:ban'),
    ('ADMIN',     'message:delete:any'),
    ('ADMIN',     'conversation:delete:any'),
    ('ADMIN',     'report:read'),
    ('ADMIN',     'report:review'),
    ('ADMIN',     'moderation:action'),
    ('ADMIN',     'moderation:revoke'),
    ('ADMIN',     'audit:read'),
    ('ADMIN',     'role:assign');
