<p align="center"><strong>LearningJ · Knowledge Service</strong></p>
<p align="center"><em>Documentos indexados com embeddings locais para o tutor responder citando fontes (F04).</em></p>
<p align="center"><a href="../../README.md">← Voltar ao README principal</a></p>

---

[Arquitetura e critérios comuns](../../README.md). Porta 8084, privada exceto status autorizado. Java 27/Spring AI 2.1, ONNX Runtime embutido no processo Java, PostgreSQL + pgvector, Kafka, Tika e parser PDF; OCR opcional em processo restrito. Sem API key generativa. Responsável por recuperar evidências, não por redigir resposta final.

## Módulos e persistência

`ingestion`, `embedding`, `retrieval`, `authorization`, `indexing`. `document` (materialId, revision, checksum, source, state, license, scope); `ingestion_job` (status, attempt, failure_code, deadline), `chunk` (id, document revision, ordinal, page/section, text, metadata, embedding_model_version), tabela vetorial com dimensão fixa por coleção/modelo, `index_generation`, ACL projetada, inbox/outbox. Estados RECEIVED/EXTRACTING/EMBEDDING/INDEXED/FAILED/REVOKED. Índice HNSW após medir recall/latência, índice relacional por scope/revision/status, FTS português/technical text. Distância cosseno se coerente com modelo e normalização. Dimensão não hardcoded em 1536: derivada do modelo validado; migração separada por geração.

## Pipeline

1. Consumir education.material.validated.v1, verificar autorização de indexação e revisão atual via Education. Criar job idempotente por material/revisão/modelo; ignorar eventos antigos.
2. Buscar arquivo por storageKey de origem conhecida com credencial de leitura restrita; conferir hash, tamanho e scanner. Sem URL arbitrária. Parser isolado com limites de CPU/memória/tempo, páginas, arquivos compactados e expansão; OCR só quando necessário. Nunca executar macro ou conteúdo ativo.
3. Extrair texto e localização (página real ou seção/slide), preservar tabelas quando possível, normalizar sem destruir código, detectar idioma e duplicatas. Chunk inicial sugerido 400–700 tokens com overlap 60–100, medir em português; usar tokenizer real, não caracteres. Preservar metadados e provenance.
4. Gerar embedding local Spring AI ONNX com modelo multilíngue licenciado; avaliar qualidade em português e código, checksum e versão fixa do modelo/tokenizer, pooling/normalização/prefixos query/document conforme treinamento. Pré-carregar modelo; limitar threads, batch e memória nativa; não baixar artefatos dinamicamente de URLs do usuário.
5. Persistir chunks e vetores em staging da revisão; somente marcar INDEXED e promover índice após completude, integridade e revisão ainda válida. Publicar knowledge.document.indexed.v1. Retry limitado, DLT e status sanitizado.
6. Consulta: autorização efetiva de ator/curso e material antes da recuperação, filtros de escopo no SQL vetorial parametrizado, topK limitado, relevância calibrada, busca híbrida FTS+vetor e deduplicação; verificar cada candidato e revisão na fonte autoritativa antes de retornar o texto. Se não houver evidência ou autorização falhar, retornar vazio/erro seguro, nunca ampliar escopo automaticamente.
7. Revogação/exclusão: marcar inelegível imediatamente na fonte, consumidor invalida estado/cache e apaga texto/vetores conforme retenção; job em andamento não ressuscita revisão removida. Backups expiram conforme política. Troca de modelo: reindexação versionada lado a lado, validação, switch e rollback sem misturar dimensões.

## Contratos

`GET /api/v1/materials/{id}/index-status` (Gateway, proprietário/colaborador autorizado); `POST /api/v1/creator/materials/{id}/reindex` (autorização + quota, 202); `POST /internal/v1/retrieval` (somente AI autenticado com identidade delegada; request query, courseId, optional lessonId, topK limitado, actor context verificável; response chunks autorizados com materialId, revision, page/section, text, score e citationId). Nunca aceitar IDs de escopo como prova de autorização. Education é autoridade de acesso ao material; Identity é autoridade de grants. Sem endpoint público de consulta vetorial bruta.

## Fases

- [x] **K01 — Fundação:** Maven, Spring AI ONNX/pgvector BOM validado com JDK 27 e arquitetura da VPS, Flyway com extensão pgvector criada por provisionamento, resource server, Kafka e testes reais. Aceite: inferência de smoke local e round-trip pgvector; sem Docker. Implementado em 2026-12-11: `./mvnw clean verify` verde (13 testes; cobertura de linhas 0,94 e branches 0,90). BOM validado com JDK 27 (`spring-ai-starter-model-transformers` é o caminho ONNX; não existe `spring-ai-starter-model-onnx` no Spring AI 2.1). Pendente: inferência de smoke local e round-trip pgvector não foram executados nesta VM — o modelo ONNX é baixado do GitHub na primeira inicialização e a extensão pgvector é criada por provisionamento, fora da migração; o IT de Flyway (`OutboxMigrationIT`) também não executou aqui. Ver status no README raiz.
- [ ] **K02 — Jobs e parser:** pipeline 1–3, deduplicação, status, retry, parser restrito, PDF/DOCX/PPTX/TXT/Markdown e OCR opcional. Aceite: arquivo corrompido, gigante, malicioso, revogado ou duplicado não vira índice válido; páginas rastreáveis.
- [ ] **K03 — Embeddings:** seleção por benchmark de recuperação em pt-BR e código, implementação da porta `EmbeddingPort`, batches e persistência, índice, checksum/model registry. Aceite: dimensão correta, vetores finitos, qualidade medida por recall@k/MRR em dataset de avaliação autorizado; teste de memória/latência e erro ONNX.
- [ ] **K04 — Retrieval seguro:** busca híbrida, filtros, authorization checks, topK, fontes e status; testes com duas organizações e cursos, fontes privadas e revogadas. Aceite: zero vazamento nos casos de teste, falha de Identity/Education não libera contexto; medir recall com filtros e avaliar busca exata como fallback quando ANN perde candidatos.
- [ ] **K05 — Ciclo de vida:** reindexação, atualização, revogação concorrente, limpeza, retenção, métricas de jobs/lag e painéis de status. Aceite: revisão antiga não retorna após revogação; replay idempotente; rollback de modelo ensaiado.
- [ ] **K06 — Hardening:** carga de ingestão e consultas concorrentes, workers separados por perfil do mesmo serviço se necessário, pools e filas limitados, testes de timeout e falha. Aceite: gates comuns, benchmarks registrados, sem afirmar capacidade sem medição.

Configuração `KNOWLEDGE_DB_URL`, `EMBEDDING_MODEL_PATH`, checksum, tokenizer, batch, threads, storage, Kafka, issuer. `./mvnw clean verify` planejado; testes com pgvector e modelo local real, fixtures sintéticas/autorais, não usar materiais privados em CI.
