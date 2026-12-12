-- F04 (K02-K05): documentos, jobs, chunks e embeddings.
-- O vetor é persistido como texto de floats normalizados e a busca é exata
-- (cosseno na aplicação sobre candidatos filtrados). A coluna pgvector e o
-- índice HNSW entram em migração própria quando a extensão estiver
-- provisionada e recall/latência forem medidos; nada aqui finge pgvector.
CREATE TABLE IF NOT EXISTS embedding_model (
    model_version VARCHAR(128) PRIMARY KEY,
    dimension INTEGER NOT NULL,
    checksum VARCHAR(64) NOT NULL,
    registered_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS indexed_document (
    material_id UUID NOT NULL,
    revision INTEGER NOT NULL,
    course_id UUID NOT NULL,
    organization_id UUID,
    owner_id UUID,
    checksum VARCHAR(64) NOT NULL,
    storage_key VARCHAR(500),
    mime_type VARCHAR(128),
    license VARCHAR(200),
    state VARCHAR(32) NOT NULL,
    failure_code VARCHAR(64),
    chunk_count INTEGER NOT NULL DEFAULT 0,
    model_version VARCHAR(128),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (material_id, revision)
);

CREATE INDEX IF NOT EXISTS idx_indexed_document_course_state
    ON indexed_document (course_id, state);
CREATE INDEX IF NOT EXISTS idx_indexed_document_org
    ON indexed_document (organization_id);

CREATE TABLE IF NOT EXISTS ingestion_job (
    id UUID PRIMARY KEY,
    material_id UUID NOT NULL,
    revision INTEGER NOT NULL,
    course_id UUID NOT NULL,
    status VARCHAR(32) NOT NULL,
    attempt INTEGER NOT NULL DEFAULT 0,
    failure_code VARCHAR(64),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_ingestion_job_material
    ON ingestion_job (material_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_ingestion_job_status
    ON ingestion_job (status, created_at);

CREATE TABLE IF NOT EXISTS document_chunk (
    id UUID PRIMARY KEY,
    material_id UUID NOT NULL,
    revision INTEGER NOT NULL,
    ordinal INTEGER NOT NULL,
    locator VARCHAR(512) NOT NULL,
    text TEXT NOT NULL,
    embedding TEXT NOT NULL,
    model_version VARCHAR(128) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (material_id, revision, ordinal)
);

CREATE INDEX IF NOT EXISTS idx_document_chunk_material
    ON document_chunk (material_id, revision);
