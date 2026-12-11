-- F02: catálogo, autoria, materiais e aprendizagem (E02–E05).
-- Não altera V1. Tabelas novas; nada de dados de outros serviços.

CREATE TABLE IF NOT EXISTS categories (
    id UUID PRIMARY KEY,
    slug VARCHAR(100) NOT NULL UNIQUE,
    name VARCHAR(100) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS tags (
    id UUID PRIMARY KEY,
    slug VARCHAR(100) NOT NULL UNIQUE,
    name VARCHAR(100) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS courses (
    id UUID PRIMARY KEY,
    slug VARCHAR(100) NOT NULL UNIQUE,
    title VARCHAR(200) NOT NULL,
    description VARCHAR(2000),
    level VARCHAR(20) NOT NULL DEFAULT 'ALL',
    workload_hours INTEGER,
    cover_url VARCHAR(500),
    category_slug VARCHAR(100) REFERENCES categories (slug),
    owner_id UUID NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    version INTEGER NOT NULL DEFAULT 1,
    scheduled_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_courses_status_created ON courses (status, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_courses_owner ON courses (owner_id);
CREATE INDEX IF NOT EXISTS idx_courses_category ON courses (category_slug);

CREATE TABLE IF NOT EXISTS course_tags (
    course_id UUID NOT NULL REFERENCES courses (id) ON DELETE CASCADE,
    tag_id UUID NOT NULL REFERENCES tags (id) ON DELETE CASCADE,
    PRIMARY KEY (course_id, tag_id)
);

CREATE TABLE IF NOT EXISTS course_objectives (
    course_id UUID NOT NULL REFERENCES courses (id) ON DELETE CASCADE,
    position INTEGER NOT NULL,
    objective VARCHAR(500) NOT NULL,
    PRIMARY KEY (course_id, position)
);

CREATE TABLE IF NOT EXISTS course_prerequisites (
    course_id UUID NOT NULL REFERENCES courses (id) ON DELETE CASCADE,
    prerequisite_course_id UUID NOT NULL REFERENCES courses (id) ON DELETE CASCADE,
    PRIMARY KEY (course_id, prerequisite_course_id)
);

CREATE TABLE IF NOT EXISTS modules (
    id UUID PRIMARY KEY,
    course_id UUID NOT NULL REFERENCES courses (id) ON DELETE CASCADE,
    title VARCHAR(200) NOT NULL,
    position INTEGER NOT NULL DEFAULT 0,
    version INTEGER NOT NULL DEFAULT 1,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_modules_course ON modules (course_id, position);

CREATE TABLE IF NOT EXISTS lessons (
    id UUID PRIMARY KEY,
    module_id UUID NOT NULL REFERENCES modules (id) ON DELETE CASCADE,
    title VARCHAR(200) NOT NULL,
    position INTEGER NOT NULL DEFAULT 0,
    kind VARCHAR(20) NOT NULL DEFAULT 'TEXT',
    version INTEGER NOT NULL DEFAULT 1,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_lessons_module ON lessons (module_id, position);

CREATE TABLE IF NOT EXISTS lesson_blocks (
    id UUID PRIMARY KEY,
    lesson_id UUID NOT NULL REFERENCES lessons (id) ON DELETE CASCADE,
    kind VARCHAR(20) NOT NULL,
    content TEXT NOT NULL,
    position INTEGER NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_blocks_lesson ON lesson_blocks (lesson_id, position);

CREATE TABLE IF NOT EXISTS course_collaborators (
    course_id UUID NOT NULL REFERENCES courses (id) ON DELETE CASCADE,
    user_id UUID NOT NULL,
    can_edit BOOLEAN NOT NULL DEFAULT false,
    can_publish BOOLEAN NOT NULL DEFAULT false,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (course_id, user_id)
);

CREATE TABLE IF NOT EXISTS reviews (
    id UUID PRIMARY KEY,
    course_id UUID NOT NULL REFERENCES courses (id) ON DELETE CASCADE,
    reviewer_id UUID NOT NULL,
    decision VARCHAR(20) NOT NULL,
    comment VARCHAR(2000),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_reviews_course ON reviews (course_id, created_at DESC);

CREATE TABLE IF NOT EXISTS course_revisions (
    id UUID PRIMARY KEY,
    course_id UUID NOT NULL REFERENCES courses (id) ON DELETE CASCADE,
    version INTEGER NOT NULL,
    title VARCHAR(200) NOT NULL,
    description VARCHAR(2000),
    level VARCHAR(20),
    workload_hours INTEGER,
    cover_url VARCHAR(500),
    created_by UUID NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (course_id, version)
);

CREATE TABLE IF NOT EXISTS materials (
    id UUID PRIMARY KEY,
    course_id UUID NOT NULL REFERENCES courses (id) ON DELETE CASCADE,
    owner_id UUID NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    storage_key VARCHAR(500) NOT NULL UNIQUE,
    checksum_sha256 VARCHAR(64),
    size_bytes BIGINT NOT NULL,
    mime_type VARCHAR(100) NOT NULL,
    license VARCHAR(200),
    index_eligible BOOLEAN NOT NULL DEFAULT false,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING_UPLOAD',
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_materials_course ON materials (course_id);
CREATE INDEX IF NOT EXISTS idx_materials_status ON materials (status);

CREATE TABLE IF NOT EXISTS upload_sessions (
    id UUID PRIMARY KEY,
    material_id UUID NOT NULL REFERENCES materials (id) ON DELETE CASCADE,
    storage_key VARCHAR(500) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS enrollments (
    user_id UUID NOT NULL,
    course_id UUID NOT NULL REFERENCES courses (id) ON DELETE CASCADE,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    enrolled_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    completed_at TIMESTAMPTZ,
    PRIMARY KEY (user_id, course_id)
);

CREATE INDEX IF NOT EXISTS idx_enrollments_course ON enrollments (course_id, status);

CREATE TABLE IF NOT EXISTS lesson_progress (
    user_id UUID NOT NULL,
    lesson_id UUID NOT NULL REFERENCES lessons (id) ON DELETE CASCADE,
    course_id UUID NOT NULL REFERENCES courses (id) ON DELETE CASCADE,
    position_seconds INTEGER NOT NULL DEFAULT 0,
    completed BOOLEAN NOT NULL DEFAULT false,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, lesson_id)
);

CREATE INDEX IF NOT EXISTS idx_progress_user_course ON lesson_progress (user_id, course_id);

CREATE TABLE IF NOT EXISTS notes (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL,
    lesson_id UUID NOT NULL REFERENCES lessons (id) ON DELETE CASCADE,
    content VARCHAR(5000) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_notes_user ON notes (user_id, updated_at DESC);

CREATE TABLE IF NOT EXISTS bookmarks (
    user_id UUID NOT NULL,
    lesson_id UUID NOT NULL REFERENCES lessons (id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, lesson_id)
);

INSERT INTO categories (id, slug, name) VALUES
    ('11111111-1111-1111-1111-111111111111', 'programacao', 'Programação'),
    ('22222222-2222-2222-2222-222222222222', 'dados', 'Dados e IA'),
    ('33333333-3333-3333-3333-333333333333', 'design', 'Design'),
    ('44444444-4444-4444-4444-444444444444', 'idiomas', 'Idiomas'),
    ('55555555-5555-5555-5555-555555555555', 'ciencia', 'Ciência')
ON CONFLICT (slug) DO NOTHING;

INSERT INTO tags (id, slug, name) VALUES
    ('66666666-6666-6666-6666-666666666666', 'java', 'Java'),
    ('77777777-7777-7777-7777-777777777777', 'spring', 'Spring'),
    ('88888888-8888-8888-8888-888888888888', 'web', 'Web'),
    ('99999999-9999-9999-9999-999999999999', 'iniciante', 'Iniciante')
ON CONFLICT (slug) DO NOTHING;
