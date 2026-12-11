CREATE TABLE IF NOT EXISTS user_profile (
    id UUID PRIMARY KEY,
    issuer VARCHAR(512) NOT NULL,
    subject VARCHAR(512) NOT NULL,
    display_name VARCHAR(120),
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    access_revision BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_user_profile_issuer_subject UNIQUE (issuer, subject)
);

CREATE INDEX IF NOT EXISTS idx_user_profile_status ON user_profile (status);

CREATE TABLE IF NOT EXISTS permission (
    code VARCHAR(128) PRIMARY KEY,
    description VARCHAR(256) NOT NULL
);

CREATE TABLE IF NOT EXISTS role (
    id UUID PRIMARY KEY,
    code VARCHAR(64) NOT NULL UNIQUE,
    description VARCHAR(256) NOT NULL,
    rank INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS role_permission (
    role_id UUID NOT NULL REFERENCES role (id),
    permission_code VARCHAR(128) NOT NULL REFERENCES permission (code),
    PRIMARY KEY (role_id, permission_code)
);

CREATE TABLE IF NOT EXISTS grant (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES user_profile (id),
    role_id UUID NOT NULL REFERENCES role (id),
    scope_type VARCHAR(32) NOT NULL,
    scope_id UUID,
    starts_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    expires_at TIMESTAMPTZ,
    revoked_at TIMESTAMPTZ,
    granted_by UUID,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    version BIGINT NOT NULL DEFAULT 0
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_grant_active
    ON grant (user_id, role_id, scope_type, COALESCE(scope_id, '00000000-0000-0000-0000-000000000000'))
    WHERE revoked_at IS NULL;
CREATE INDEX IF NOT EXISTS idx_grant_user ON grant (user_id, revoked_at);
CREATE INDEX IF NOT EXISTS idx_grant_scope ON grant (scope_type, scope_id, revoked_at);

CREATE TABLE IF NOT EXISTS creator_application (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES user_profile (id),
    requested_role VARCHAR(64) NOT NULL,
    justification VARCHAR(2000) NOT NULL,
    scope_type VARCHAR(32) NOT NULL,
    scope_id UUID,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    decided_by UUID,
    decided_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    version BIGINT NOT NULL DEFAULT 0
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_creator_application_pending
    ON creator_application (user_id, requested_role, scope_type, COALESCE(scope_id, '00000000-0000-0000-0000-000000000000'))
    WHERE status = 'PENDING';
CREATE INDEX IF NOT EXISTS idx_creator_application_status ON creator_application (status, created_at);

CREATE TABLE IF NOT EXISTS organization (
    id UUID PRIMARY KEY,
    name VARCHAR(200) NOT NULL,
    slug VARCHAR(200) NOT NULL UNIQUE,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    created_by UUID,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    version BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS membership (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organization (id),
    user_id UUID NOT NULL REFERENCES user_profile (id),
    role VARCHAR(64) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    version BIGINT NOT NULL DEFAULT 0
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_membership_active
    ON membership (organization_id, user_id) WHERE status = 'ACTIVE';
CREATE INDEX IF NOT EXISTS idx_membership_user ON membership (user_id, status);

CREATE TABLE IF NOT EXISTS invitation (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organization (id),
    invited_role VARCHAR(64) NOT NULL,
    token_hash CHAR(64) NOT NULL UNIQUE,
    expires_at TIMESTAMPTZ NOT NULL,
    accepted_at TIMESTAMPTZ,
    revoked_at TIMESTAMPTZ,
    created_by UUID NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_invitation_org ON invitation (organization_id, expires_at);

CREATE TABLE IF NOT EXISTS audit_entry (
    id UUID PRIMARY KEY,
    actor_id UUID,
    action VARCHAR(128) NOT NULL,
    target_type VARCHAR(128) NOT NULL,
    target_id UUID,
    detail VARCHAR(1024) NOT NULL DEFAULT '',
    occurred_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_audit_actor ON audit_entry (actor_id, occurred_at);
CREATE INDEX IF NOT EXISTS idx_audit_target ON audit_entry (target_type, target_id, occurred_at);

CREATE TABLE IF NOT EXISTS revoked_token (
    jti VARCHAR(512) PRIMARY KEY,
    subject VARCHAR(512) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_revoked_token_expires ON revoked_token (expires_at);

-- Catálogo de permissões (fechado: a UI não inventa ações executáveis)
INSERT INTO permission (code, description) VALUES
    ('course:create', 'Criar cursos'),
    ('course:edit', 'Editar cursos próprios ou no escopo concedido'),
    ('course:publish', 'Publicar cursos'),
    ('material:upload', 'Enviar materiais'),
    ('assessment:manage', 'Gerenciar avaliações'),
    ('research:publish', 'Publicar pesquisas'),
    ('theme:publish', 'Publicar temas'),
    ('theme:manage', 'Gerenciar temas'),
    ('role:assign', 'Atribuir papéis e concessões'),
    ('creator:review', 'Revisar pedidos de criador'),
    ('organization:create', 'Criar organizações'),
    ('organization:manage', 'Gerenciar organizações'),
    ('invitation:manage', 'Gerenciar convites'),
    ('user:manage', 'Suspender, reativar e excluir usuários'),
    ('audit:read', 'Ler trilha de auditoria'),
    ('content:moderate', 'Moderar conteúdo')
ON CONFLICT (code) DO NOTHING;

INSERT INTO role (id, code, description, rank) VALUES
    (gen_random_uuid(), 'STUDENT', 'Estudante', 10),
    (gen_random_uuid(), 'AUTHOR', 'Autor', 20),
    (gen_random_uuid(), 'TEACHER', 'Professor', 30),
    (gen_random_uuid(), 'RESEARCHER', 'Pesquisador', 30),
    (gen_random_uuid(), 'MENTOR', 'Mentor', 30),
    (gen_random_uuid(), 'REVIEWER', 'Revisor de pedidos de criador', 40),
    (gen_random_uuid(), 'MODERATOR', 'Moderador de conteúdo', 40),
    (gen_random_uuid(), 'CONTENT_MANAGER', 'Gestor de conteúdo', 50),
    (gen_random_uuid(), 'THEME_MANAGER', 'Gestor de temas', 50),
    (gen_random_uuid(), 'ORGANIZATION_ADMIN', 'Administrador de organização', 60),
    (gen_random_uuid(), 'ADMIN', 'Administrador da plataforma', 80),
    (gen_random_uuid(), 'SUPER_ADMIN', 'Super administrador', 100)
ON CONFLICT (code) DO NOTHING;

INSERT INTO role_permission (role_id, permission_code)
SELECT r.id, p.code FROM role r JOIN permission p ON p.code IN (
    'course:create', 'course:edit', 'material:upload', 'assessment:manage'
) WHERE r.code = 'TEACHER'
ON CONFLICT DO NOTHING;

INSERT INTO role_permission (role_id, permission_code)
SELECT r.id, p.code FROM role r JOIN permission p ON p.code IN (
    'research:publish', 'course:create', 'material:upload'
) WHERE r.code = 'RESEARCHER'
ON CONFLICT DO NOTHING;

INSERT INTO role_permission (role_id, permission_code)
SELECT r.id, p.code FROM role r JOIN permission p ON p.code IN (
    'course:create', 'course:edit', 'material:upload'
) WHERE r.code = 'AUTHOR'
ON CONFLICT DO NOTHING;

INSERT INTO role_permission (role_id, permission_code)
SELECT r.id, p.code FROM role r JOIN permission p ON p.code IN (
    'course:edit', 'assessment:manage'
) WHERE r.code = 'MENTOR'
ON CONFLICT DO NOTHING;

INSERT INTO role_permission (role_id, permission_code)
SELECT r.id, p.code FROM role r JOIN permission p ON p.code = 'creator:review'
WHERE r.code = 'REVIEWER'
ON CONFLICT DO NOTHING;

INSERT INTO role_permission (role_id, permission_code)
SELECT r.id, p.code FROM role r JOIN permission p ON p.code = 'content:moderate'
WHERE r.code = 'MODERATOR'
ON CONFLICT DO NOTHING;

INSERT INTO role_permission (role_id, permission_code)
SELECT r.id, p.code FROM role r JOIN permission p ON p.code IN (
    'course:publish', 'material:upload', 'assessment:manage', 'content:moderate'
) WHERE r.code = 'CONTENT_MANAGER'
ON CONFLICT DO NOTHING;

INSERT INTO role_permission (role_id, permission_code)
SELECT r.id, p.code FROM role r JOIN permission p ON p.code IN (
    'theme:publish', 'theme:manage'
) WHERE r.code = 'THEME_MANAGER'
ON CONFLICT DO NOTHING;

INSERT INTO role_permission (role_id, permission_code)
SELECT r.id, p.code FROM role r JOIN permission p ON p.code IN (
    'organization:manage', 'invitation:manage', 'course:create', 'course:edit', 'material:upload'
) WHERE r.code = 'ORGANIZATION_ADMIN'
ON CONFLICT DO NOTHING;

INSERT INTO role_permission (role_id, permission_code)
SELECT r.id, p.code FROM role r JOIN permission p ON TRUE
WHERE r.code IN ('ADMIN', 'SUPER_ADMIN')
ON CONFLICT DO NOTHING;
