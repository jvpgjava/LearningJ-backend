-- F04 (A02-A04): conversas do tutor, mensagens, citações, uso e quotas.
CREATE TABLE IF NOT EXISTS ai_conversation (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL,
    course_id UUID NOT NULL,
    lesson_id UUID,
    title VARCHAR(200),
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_ai_conversation_owner
    ON ai_conversation (owner_id, updated_at DESC);

CREATE TABLE IF NOT EXISTS ai_message (
    id UUID PRIMARY KEY,
    conversation_id UUID NOT NULL REFERENCES ai_conversation (id),
    role VARCHAR(16) NOT NULL,
    content TEXT NOT NULL,
    status VARCHAR(32) NOT NULL,
    provider VARCHAR(64),
    model VARCHAR(128),
    prompt_tokens INTEGER NOT NULL DEFAULT 0,
    completion_tokens INTEGER NOT NULL DEFAULT 0,
    idempotency_key VARCHAR(128),
    reply_to_id UUID,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_ai_message_conversation
    ON ai_message (conversation_id, created_at DESC, id DESC);
CREATE UNIQUE INDEX IF NOT EXISTS uq_ai_message_idempotency
    ON ai_message (conversation_id, idempotency_key)
    WHERE idempotency_key IS NOT NULL;

CREATE TABLE IF NOT EXISTS ai_message_citation (
    message_id UUID NOT NULL REFERENCES ai_message (id),
    citation_id UUID NOT NULL,
    material_id UUID NOT NULL,
    revision INTEGER NOT NULL,
    locator VARCHAR(512) NOT NULL,
    revoked BOOLEAN NOT NULL DEFAULT FALSE,
    PRIMARY KEY (message_id, citation_id)
);

CREATE INDEX IF NOT EXISTS idx_ai_citation_material
    ON ai_message_citation (material_id);

CREATE TABLE IF NOT EXISTS ai_usage_ledger (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL,
    conversation_id UUID,
    provider VARCHAR(64) NOT NULL,
    model VARCHAR(128),
    prompt_tokens INTEGER NOT NULL DEFAULT 0,
    completion_tokens INTEGER NOT NULL DEFAULT 0,
    estimated_cost_micros BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_ai_usage_user
    ON ai_usage_ledger (user_id, created_at DESC);

CREATE TABLE IF NOT EXISTS ai_quota_policy (
    id INTEGER PRIMARY KEY,
    daily_token_budget BIGINT NOT NULL,
    daily_request_budget BIGINT NOT NULL,
    max_concurrent_per_user INTEGER NOT NULL,
    max_output_tokens INTEGER NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    updated_by UUID
);
