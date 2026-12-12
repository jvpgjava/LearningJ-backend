-- F05 (A05/A06): jobs de geração estruturada, revisão humana e importação.
CREATE TABLE IF NOT EXISTS ai_generation_job (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL,
    kind VARCHAR(32) NOT NULL,
    status VARCHAR(32) NOT NULL,
    topic VARCHAR(500) NOT NULL,
    difficulty VARCHAR(16),
    language VARCHAR(16),
    prompt_version VARCHAR(32) NOT NULL,
    provider VARCHAR(64),
    model VARCHAR(128),
    fallback BOOLEAN NOT NULL DEFAULT FALSE,
    output_json JSONB,
    answer_key_json JSONB,
    error_code VARCHAR(64),
    idempotency_key VARCHAR(128),
    request_hash VARCHAR(64) NOT NULL,
    imported_id UUID,
    reviewed_by UUID,
    reviewed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_ai_generation_owner
    ON ai_generation_job (owner_id, created_at DESC);
CREATE UNIQUE INDEX IF NOT EXISTS uq_ai_generation_idempotency
    ON ai_generation_job (owner_id, idempotency_key)
    WHERE idempotency_key IS NOT NULL;
