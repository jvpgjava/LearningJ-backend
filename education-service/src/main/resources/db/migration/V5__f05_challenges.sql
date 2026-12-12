-- F05 (E09): desafios originais, versões imutáveis, submissões e fila do runner.
-- Execução permanece desabilitada por feature flag até o gate R04 passar
-- em host isolado; nenhum resultado é fingido sem runner validado.
CREATE TABLE IF NOT EXISTS challenge (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT',
    current_version INTEGER NOT NULL DEFAULT 1,
    published_version INTEGER,
    validation_status VARCHAR(32) NOT NULL DEFAULT 'NOT_VALIDATED',
    validated_version INTEGER,
    reviewed_by UUID,
    reviewed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_challenge_status ON challenge (status, updated_at DESC);
CREATE INDEX IF NOT EXISTS idx_challenge_owner ON challenge (owner_id, updated_at DESC);

CREATE TABLE IF NOT EXISTS challenge_version (
    id UUID PRIMARY KEY,
    challenge_id UUID NOT NULL REFERENCES challenge (id),
    version INTEGER NOT NULL,
    title VARCHAR(300) NOT NULL,
    difficulty VARCHAR(16) NOT NULL,
    tags JSONB NOT NULL,
    objectives JSONB NOT NULL,
    statement TEXT NOT NULL,
    constraints_json JSONB NOT NULL,
    input_contract TEXT NOT NULL,
    output_contract TEXT NOT NULL,
    examples JSONB NOT NULL,
    starter_code JSONB NOT NULL,
    reference_solution JSONB NOT NULL,
    public_tests JSONB NOT NULL,
    hidden_tests JSONB NOT NULL,
    expected_complexity VARCHAR(200) NOT NULL,
    hints JSONB NOT NULL,
    rationale TEXT NOT NULL,
    time_limit_ms INTEGER NOT NULL,
    memory_limit_mb INTEGER NOT NULL,
    max_code_bytes INTEGER NOT NULL,
    created_by UUID NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    UNIQUE (challenge_id, version)
);

CREATE TABLE IF NOT EXISTS challenge_submission (
    id UUID PRIMARY KEY,
    challenge_id UUID NOT NULL REFERENCES challenge (id),
    challenge_version INTEGER NOT NULL,
    user_id UUID NOT NULL,
    language VARCHAR(16) NOT NULL,
    code TEXT NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'QUEUED',
    verdict VARCHAR(32),
    stdout TEXT,
    stderr TEXT,
    runtime_ms BIGINT,
    memory_kb BIGINT,
    test_results JSONB,
    idempotency_key VARCHAR(128),
    request_hash VARCHAR(64) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_submission_user
    ON challenge_submission (user_id, created_at DESC);
CREATE UNIQUE INDEX IF NOT EXISTS uq_submission_idempotency
    ON challenge_submission (user_id, idempotency_key)
    WHERE idempotency_key IS NOT NULL;

CREATE TABLE IF NOT EXISTS runner_job (
    job_ref UUID PRIMARY KEY,
    purpose VARCHAR(32) NOT NULL,
    challenge_id UUID NOT NULL REFERENCES challenge (id),
    challenge_version INTEGER NOT NULL,
    submission_id UUID REFERENCES challenge_submission (id),
    status VARCHAR(32) NOT NULL DEFAULT 'QUEUED',
    result_hash VARCHAR(64),
    expires_at TIMESTAMPTZ NOT NULL,
    claimed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_runner_job_status ON runner_job (status, created_at);

CREATE TABLE IF NOT EXISTS ai_imported_draft (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL,
    generation_job_id UUID NOT NULL UNIQUE,
    kind VARCHAR(32) NOT NULL,
    content JSONB NOT NULL,
    answer_key JSONB,
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT',
    challenge_id UUID REFERENCES challenge (id),
    created_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_ai_draft_owner ON ai_imported_draft (owner_id, created_at DESC);
