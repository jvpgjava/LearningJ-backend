-- F03: avaliações (E06), trilhas e projetos (E07) e certificados (E08).
-- Não altera V1/V3. Tabelas novas; nada de dados de outros serviços.
-- Gabarito (answer_options.correct) fica só no banco; nunca vai para DTO público.

CREATE TABLE IF NOT EXISTS questions (
    id UUID PRIMARY KEY,
    course_id UUID NOT NULL REFERENCES courses (id) ON DELETE CASCADE,
    title VARCHAR(200) NOT NULL,
    type VARCHAR(20) NOT NULL,
    current_version INTEGER NOT NULL DEFAULT 1,
    created_by UUID NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_questions_course ON questions (course_id);

CREATE TABLE IF NOT EXISTS question_versions (
    id UUID PRIMARY KEY,
    question_id UUID NOT NULL REFERENCES questions (id) ON DELETE CASCADE,
    version INTEGER NOT NULL,
    statement TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (question_id, version)
);

CREATE TABLE IF NOT EXISTS answer_options (
    id UUID PRIMARY KEY,
    question_version_id UUID NOT NULL REFERENCES question_versions (id) ON DELETE CASCADE,
    text VARCHAR(2000) NOT NULL,
    correct BOOLEAN NOT NULL DEFAULT false,
    position INTEGER NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_options_version ON answer_options (question_version_id, position);

CREATE TABLE IF NOT EXISTS quizzes (
    id UUID PRIMARY KEY,
    course_id UUID NOT NULL REFERENCES courses (id) ON DELETE CASCADE,
    title VARCHAR(200) NOT NULL,
    description VARCHAR(2000),
    passing_score DOUBLE PRECISION NOT NULL DEFAULT 60,
    duration_minutes INTEGER,
    max_attempts INTEGER,
    feedback_policy VARCHAR(20) NOT NULL DEFAULT 'SCORE_ONLY',
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    created_by UUID NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_quizzes_course ON quizzes (course_id);

CREATE TABLE IF NOT EXISTS quiz_questions (
    quiz_id UUID NOT NULL REFERENCES quizzes (id) ON DELETE CASCADE,
    question_id UUID NOT NULL REFERENCES questions (id) ON DELETE CASCADE,
    question_version_id UUID NOT NULL REFERENCES question_versions (id) ON DELETE CASCADE,
    position INTEGER NOT NULL DEFAULT 0,
    points DOUBLE PRECISION NOT NULL DEFAULT 1,
    PRIMARY KEY (quiz_id, question_id)
);

CREATE TABLE IF NOT EXISTS attempts (
    id UUID PRIMARY KEY,
    quiz_id UUID NOT NULL REFERENCES quizzes (id) ON DELETE CASCADE,
    user_id UUID NOT NULL,
    attempt_number INTEGER NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'IN_PROGRESS',
    question_order TEXT NOT NULL DEFAULT '',
    option_order TEXT NOT NULL DEFAULT '{}',
    started_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    submitted_at TIMESTAMPTZ,
    score DOUBLE PRECISION,
    passed BOOLEAN,
    late BOOLEAN NOT NULL DEFAULT false,
    UNIQUE (quiz_id, user_id, attempt_number)
);

CREATE INDEX IF NOT EXISTS idx_attempts_quiz_user ON attempts (quiz_id, user_id, attempt_number);
CREATE INDEX IF NOT EXISTS idx_attempts_user ON attempts (user_id, started_at DESC);

CREATE TABLE IF NOT EXISTS attempt_answers (
    attempt_id UUID NOT NULL REFERENCES attempts (id) ON DELETE CASCADE,
    question_id UUID NOT NULL,
    question_version_id UUID NOT NULL REFERENCES question_versions (id) ON DELETE CASCADE,
    selected_option_ids TEXT NOT NULL DEFAULT '',
    answer_text VARCHAR(10000),
    auto_score DOUBLE PRECISION,
    manual_score DOUBLE PRECISION,
    feedback VARCHAR(2000),
    PRIMARY KEY (attempt_id, question_id)
);

CREATE TABLE IF NOT EXISTS rubrics (
    id UUID PRIMARY KEY,
    quiz_id UUID NOT NULL REFERENCES quizzes (id) ON DELETE CASCADE,
    title VARCHAR(200) NOT NULL,
    created_by UUID NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS rubric_criteria (
    id UUID PRIMARY KEY,
    rubric_id UUID NOT NULL REFERENCES rubrics (id) ON DELETE CASCADE,
    title VARCHAR(200) NOT NULL,
    max_score DOUBLE PRECISION NOT NULL DEFAULT 1,
    description VARCHAR(1000)
);

CREATE TABLE IF NOT EXISTS grades (
    attempt_id UUID PRIMARY KEY REFERENCES attempts (id) ON DELETE CASCADE,
    grader_id UUID NOT NULL,
    score DOUBLE PRECISION NOT NULL,
    passed BOOLEAN NOT NULL,
    feedback VARCHAR(2000),
    rubric_scores TEXT NOT NULL DEFAULT '{}',
    graded_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS learning_paths (
    id UUID PRIMARY KEY,
    title VARCHAR(200) NOT NULL,
    description VARCHAR(2000),
    owner_id UUID NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_paths_owner ON learning_paths (owner_id);
CREATE INDEX IF NOT EXISTS idx_paths_status ON learning_paths (status, created_at DESC);

CREATE TABLE IF NOT EXISTS path_courses (
    path_id UUID NOT NULL REFERENCES learning_paths (id) ON DELETE CASCADE,
    course_id UUID NOT NULL REFERENCES courses (id) ON DELETE CASCADE,
    position INTEGER NOT NULL DEFAULT 0,
    prerequisite_course_id UUID REFERENCES courses (id) ON DELETE CASCADE,
    PRIMARY KEY (path_id, course_id)
);

CREATE TABLE IF NOT EXISTS project_submissions (
    id UUID PRIMARY KEY,
    path_id UUID NOT NULL REFERENCES learning_paths (id) ON DELETE CASCADE,
    user_id UUID NOT NULL,
    title VARCHAR(200) NOT NULL,
    description VARCHAR(2000),
    portfolio_url VARCHAR(500) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'SUBMITTED',
    feedback VARCHAR(2000),
    submitted_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    reviewed_at TIMESTAMPTZ
);

CREATE INDEX IF NOT EXISTS idx_projects_path ON project_submissions (path_id, submitted_at DESC);
CREATE INDEX IF NOT EXISTS idx_projects_user ON project_submissions (user_id, submitted_at DESC);

CREATE TABLE IF NOT EXISTS certificates (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL,
    course_id UUID NOT NULL REFERENCES courses (id) ON DELETE CASCADE,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    shared BOOLEAN NOT NULL DEFAULT false,
    issued_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    revoked_at TIMESTAMPTZ,
    UNIQUE (user_id, course_id)
);

CREATE INDEX IF NOT EXISTS idx_certificates_user ON certificates (user_id, issued_at DESC);

CREATE TABLE IF NOT EXISTS verification_codes (
    code VARCHAR(32) PRIMARY KEY,
    certificate_id UUID NOT NULL REFERENCES certificates (id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS certificate_revocations (
    id UUID PRIMARY KEY,
    certificate_id UUID NOT NULL REFERENCES certificates (id) ON DELETE CASCADE,
    reason VARCHAR(1000),
    revoked_by UUID NOT NULL,
    revoked_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
