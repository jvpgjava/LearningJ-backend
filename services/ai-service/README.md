<p align="center"><strong>LearningJ · AI Service</strong></p>
<p align="center"><em>Inteligência generativa com quotas justas — nunca atrás de paywall de conteúdo (F04).</em></p>
<p align="center"><a href="../../README.md">← Voltar ao README principal</a></p>

---

[Arquitetura e critérios comuns](../../README.md). Porta 8085. Spring AI 2.1, Java 27, PostgreSQL, Redis, Kafka. Único serviço com a chave da API parceira. Não hospeda embeddings nem acessa tabelas pgvector: recupera fontes autorizadas via Knowledge. Domínio independente do Spring AI e do fornecedor; a implementação concreta fica no adapter.

## Módulos e contratos

`conversation`, `tutor`, `generation`, `quota`, `evaluation`, `provider`. Entidades: conversation (owner, scope, retention), message (role, content, status), message_citation (sourceId, revision, locator), prompt_version, generation_job, generated_draft, usage_ledger, quota_policy, evaluation_case, outbox/inbox. Prompts versionados em recursos técnicos ou banco, não em arquivos MD de instrução de agente. Idempotency key por usuário/operação; nunca compartilhar cache de respostas privadas entre usuários. Limites de contexto, tokens, chamadas, custo e tempo configuráveis.

| Rota v1 | Operação |
|---|---|
| POST /api/v1/ai/conversations | iniciar conversa com escopo autorizado |
| GET/DELETE /api/v1/ai/conversations/{id} | consultar/apagar conversa própria |
| POST /api/v1/ai/conversations/{id}/messages | enviar pergunta; resposta SSE ou job conforme contrato |
| GET /api/v1/ai/conversations/{id}/messages | histórico paginado próprio |
| POST /api/v1/ai/generations | job 202: QUIZ, FLASHCARDS, SUMMARY, STUDY_PLAN, CHALLENGE, LESSON_DRAFT |
| GET /api/v1/ai/generations/{id} | status/rascunho de geração própria ou de equipe autorizada |
| POST /api/v1/ai/generations/{id}/cancel | cancelar job autorizado |
| GET /api/v1/ai/me/usage | consumo e quotas do usuário |
| GET/PATCH /api/v1/admin/ai/policies | administração com permissão granular e auditoria |

SSE via POST com fetch streaming web e Ktor mobile; eventos `metadata`, `delta`, `citation`, `done`, `error`; IDs para correlação, heartbeat, cancelamento por desconexão e estado final persistido. Não colocar token em query string. Nunca devolver stack traces ou chave do provedor. Para resposta interrompida marcar incompleta, não fingir sucesso.

## Tutor RAG

- Receber identidade autenticada e escopo, conferir matrícula/visibilidade/permissão atual. Não confiar em courseId/lessonId do cliente. Carregar somente histórico permitido e recuperar fontes do Knowledge via porta `KnowledgeRetrievalPort`. Se não houver fontes suficientes, dizer que não há evidência no material, podendo separar conhecimento geral claramente se política permitir.
- Antes de enviar conteúdo ao fornecedor, confirmar acesso e política de transferência/licença/retenção; por padrão não enviar documentos de pesquisa privados ou dados sensíveis à API externa sem autorização específica. Minimizar trechos, sem payload de documento integral. Redação de PII quando aplicável. A parceria não elimina necessidade de revisar contrato, retenção e tratamento de dados.
- Tratar prompt de usuário, documentos e resposta do modelo como dados não confiáveis. Não disponibilizar ferramentas de publicação, SQL, acesso a filesystem, HTTP livre ou administração. Construir contexto com delimitação, allowlist de fontes e limites; validar saída estruturada. Prompt injection não é resolvido apenas com system prompt.
- A resposta cita apenas citationIds realmente recuperados e autorizados; backend resolve material, página/seção e link autorizado. Filtrar referências fabricadas. Em streams de conteúdo restrito, revalidar acesso antes de iniciar e durante operações longas; cancelar ao receber revogação; acesso já exibido não pode ser desfeito. Não prometer revogação retroativa de texto já entregue.
- Quotas por ator/escopo, orçamento de tokens, limitação de concorrência, filas, timeouts, circuit breaker, cancelamento; contabilizar uso real quando API fornecer. Sem retries cegos após início de stream ou job potencialmente faturado; idempotência e reconciliação.

## Geração de desafios e questões

Saída estruturada validada por schema: title, difficulty, tags, objectives, statement, constraints, input/output contract, examples, starterCode por linguagem, referenceSolution, publicTests, hiddenTests, expectedComplexity, hints, rationale. Gerar enunciados originais, sem copiar LeetCode ou bases proprietárias. Questões possuem gabarito/justificativa separados de DTOs de aluno. Não publicar automaticamente. Education valida solução de referência e testes no runner, casos extremos e revisão humana. Modelo não executa código e não dá veredito final. Dicas progressivas não revelam testes ocultos nem resposta completa por padrão.

## Fases

- [x] **A01 — Fundação:** Maven, hexagonal, Spring AI com provider port, storage de job/conversa, outbox/inbox, configuração de secrets e validação de compatibilidade. Aceite: build, ausência de chave em fontes/logs e adapter fake somente em teste. Implementado em 2026-12-11: `./mvnw clean verify` verde (13 testes; cobertura de linhas 0,93 e branches 0,90). Aceite com banco real pendente: o IT de Flyway (`OutboxMigrationIT`) não executou nesta VM — ver status no README raiz.
- [x] **A02 — Provedor parceiro:** validar contrato oficial da API (não presumir OpenAI-compatible), modelos, limites, preço/quotas, tratamento de dados, TLS, timeouts, fallback explícito; WireMock para contrato e smoke opcional protegido. Aceite: 401/429/5xx/timeout e cancelamento não vazam segredos; resposta não é mock em produção. Implementado em 2026-12-11 (F04): `ProviderPort` independente de fornecedor; adapter HTTP só quando o operador seleciona `AI_PROVIDER_TYPE=http` (base URL em allowlist HTTPS, chave só por `AI_PROVIDER_API_KEY`, timeouts, 401/429/5xx/timeout mapeados sem vazar segredo nem corpo do provedor, testes de contrato com servidor stub). Sem provedor configurado, fallback extrativo offline rotulado (`offline-extractive`/`none`/`fallback:true`), nunca apresentado como modelo real. **Pendente:** validar contrato/preço/tratamento de dados do fornecedor escolhido e smoke real protegido — nenhuma chamada externa foi feita nesta fase.
- [x] **A03 — Tutor contextual:** conversar por curso/aula, RAG, citações, histórico, streaming SSE, ações explicar/resumir/exemplo, política de acesso e resposta sem evidência. Aceite: referências verificáveis, BOLA, prompt injection direto/indireto e revogação negativos; API externa recebe apenas contexto autorizado. Implementado em 2026-12-11 (F04): conversas por curso/aula com acesso conferido no education-service (criação e cada mensagem), histórico próprio paginado por cursor, recuperação só via `KnowledgeRetrievalPort`, citações verificáveis com remoção de marcadores fabricados, SSE `metadata/delta/citation/done/error` com cancelamento por desconexão (resposta `INCOMPLETE`), ações ASK/EXPLAIN/SUMMARIZE/EXAMPLE, resposta sem evidência honesta, fontes delimitadas como dado não confiável e revogação marcando citações históricas. Contrato em `ai-service/src/main/resources/openapi.yaml`.
- [x] **A04 — Quotas e qualidade:** token budget, concorrência, fair-use, custo, cache somente seguro, métricas, painel de políticas; dataset pt-BR com groundedness, citation accuracy, casos sem resposta, latência e custo. Aceite: limites 429 e fila cheia 503, testes determinísticos com respostas simuladas, avaliação real registrada separadamente. Implementado em 2026-12-11 (F04): orçamento diário de tokens/requisições com ledger de uso e custo estimado, concorrência por usuário, 429 `quota_exceeded` e 503 `queue_full` antes do stream, `GET /api/v1/ai/me/usage`, políticas em `GET/PATCH /api/v1/admin/ai/policies` (permissão `ai:manage`), idempotência por usuário/conversa como único cache (nada compartilhado entre usuários). Verificado offline: `./mvnw -o -pl ai-service verify` verde (58 testes; linhas 0,903, branches 0,716; IT de Flyway pulado sem banco). **Pendente:** avaliação real pt-BR (groundedness/citation accuracy/latência/custo) com provedor configurado.
- [ ] **A05 — Assistente de autoria:** jobs assíncronos de questões, aulas, flashcards, resumo e plano de estudo; schema, versão de prompt, revisão e importação em Education. Aceite: saída inválida não vira rascunho válido; questões não publicadas e gabaritos protegidos.
- [ ] **A06 — Code Arena IA:** desafios originais por nível/tema, dicas graduais, revisão de código com permissão; jobs e rascunhos, contrato para Education. Aceite: geração validada estruturalmente, solução/testes passam pelo runner antes de publicação, sem acesso à rede/execução pelo modelo.
- [ ] **A07 — Hardening:** isolamento de sessões, retenção/exclusão, redaction, carga SSE, falhas de Knowledge/provider, retries e reprocessamento, cobertura. Aceite: gates comuns, recursos liberados ao cancelar, sem alegar prevenção total de prompt injection.

Eventos ai.generation.requested.v1 e ai.generation.completed.v1; consumir education.material.revoked.v1 para cancelar/inutilizar contexto e histórico elegível conforme política. `AI_PROVIDER_API_KEY` apenas no host AI via Jenkins/secret store; `AI_PROVIDER_BASE_URL` configurado por operador e allowlist, jamais por usuário. `AI_DB_URL`, issuer, Kafka, Knowledge URL, quotas. Build planejado `./mvnw clean verify`; testes reais PostgreSQL/Kafka, testes do contrato de recuperação e fixtures autorizadas.
