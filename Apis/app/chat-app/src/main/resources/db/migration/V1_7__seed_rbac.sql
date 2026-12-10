INSERT INTO roles (code, name, description, display_order, is_system) VALUES
    ('USER',        'Usuário',             'Permissões básicas de qualquer conta',                0, true),
    ('MODERATOR',   'Moderador',           'Analisa denúncias e aplica ações de moderação',       1, true),
    ('ADMIN',       'Administrador',       'Acesso total à administração da plataforma',          2, true),
    ('SUPER_ADMIN', 'Super administrador', 'Controle total do sistema, incluindo papéis e permissões', 3, true);

INSERT INTO permissions (code, name, resource, action, description, display_order, is_system) VALUES
    ('passkey:read:any', 'Ver passkeys',     'passkey', 'read:any', 'Consultar passkeys de qualquer usuário', 80, true),
    ('passkey:revoke',   'Revogar passkeys', 'passkey', 'revoke',   'Revogar passkeys de qualquer usuário',   81, true),
    ('user:read:any',           'Ver qualquer usuário',      'user',         'read:any',   'Ver dados de qualquer usuário',                10, true),
    ('user:suspend',            'Suspender usuário',         'user',         'suspend',    'Suspender usuários',                           11, true),
    ('user:ban',                'Banir usuário',             'user',         'ban',        'Banir usuários',                               12, true),
    ('message:delete:any',      'Apagar qualquer mensagem',  'message',      'delete:any', 'Apagar qualquer mensagem',                     20, true),
    ('conversation:delete:any', 'Apagar qualquer conversa',  'conversation', 'delete:any', 'Apagar qualquer conversa ou grupo',            30, true),
    ('report:read',             'Listar denúncias',          'report',       'read',       'Listar denúncias',                             40, true),
    ('report:review',           'Revisar denúncias',         'report',       'review',     'Assumir e resolver denúncias',                 41, true),
    ('moderation:action',       'Aplicar moderação',         'moderation',   'action',     'Aplicar ações de moderação',                   50, true),
    ('moderation:revoke',       'Revogar moderação',         'moderation',   'revoke',     'Revogar ações de moderação',                   51, true),
    ('audit:read',              'Consultar auditoria',       'audit',        'read',       'Consultar o log de auditoria',                 60, true),
    ('role:assign',             'Atribuir papéis',           'role',         'assign',     'Atribuir e remover papéis',                    70, true),
    ('permission:assign',       'Atribuir permissões',       'permission',   'assign',     'Atribuir e remover permissões de papéis',      71, true),
    ('system:all',              'Acesso total',              'system',       'all',        'Curinga: libera qualquer permissão do sistema', 99, true);

INSERT INTO role_permissions (role_code, permission_code) VALUES

    ('MODERATOR', 'user:read:any'),
    ('MODERATOR', 'user:suspend'),
    ('MODERATOR', 'message:delete:any'),
    ('MODERATOR', 'report:read'),
    ('MODERATOR', 'report:review'),
    ('MODERATOR', 'moderation:action'),
    ('ADMIN', 'passkey:read:any'),
    ('ADMIN', 'passkey:revoke'),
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

INSERT INTO role_permissions (role_code, permission_code)
SELECT 'SUPER_ADMIN', p.code
FROM permissions p;