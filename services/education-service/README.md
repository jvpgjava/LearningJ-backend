# Education Service

[Arquitetura e critérios comuns](../../README.md). Porta 8082. Java 27/Spring Boot/PostgreSQL/Kafka. Dono de conteúdo educacional, materiais, avaliações, aprendizagem e desafios. Nenhuma credencial de modelo neste serviço. Autorizações consultam Identity e propriedade local.

## Domínios e dados

| Módulo hexagonal | Entidades principais |
|---|---|
| catalog | category, tag, course, course_version, module, lesson, lesson_block |
| authoring | course_collaborator, review, publication, revision |
| material | material, material_revision, upload_session, license, scan_status |
| learning | enrollment, lesson_progress, study_session, note, bookmark, learning_path, path_course |
| assessment | question, question_version, answer_option, quiz, quiz_question, attempt, attempt_answer, rubric, grade |
| certificate | certificate, verification_code, revocation |
| challenge | challenge, challenge_version, test_case, language_template, submission, evaluation_attempt |

Cada versão publicada é imutável; edições geram revisão, progresso vinculado a versão/lesson ID estável com regra explícita de migração. Curso DRAFT → IN_REVIEW → APPROVED → PUBLISHED → ARCHIVED; rejeição retorna ao rascunho com parecer. Material PENDING_UPLOAD → QUARANTINED → VALIDATED ou REJECTED → REVOKED. Questão versionada, gabarito e teste oculto nunca em DTO público. Matrícula única por usuário/curso, progresso idempotente, certificado único por conclusão, notas com histórico auditável. Arquivo privado, nome sanitizado, checksum, tamanho, MIME, proprietário, licença, visibilidade e elegibilidade para IA. URLs assinadas curtas somente após autorização; revogação imediata para novas URLs, TTL limita acesso de URL já emitida. Arquivo de pesquisa restrito não vira público por indexação.

## APIs previstas (v1)

| Rota (prefixo /api/v1) | Operações |
|---|---|
| /courses, /courses/{slug} | GET catálogo publicado, filtros, detalhes |
| /creator/courses | GET/POST próprios e colaborativos |
| /creator/courses/{id}/modules, /lessons | POST/PATCH/DELETE no escopo autorizado; IDs aninhados validados |
| /creator/courses/{id}/submit-review, /review, /publish | POST transições de estado |
| /materials/uploads, /materials/{id}/complete, /materials/{id}/download | POST iniciar/finalizar, GET URL autorizada |
| /courses/{id}/enrollments, /me/enrollments | POST/DELETE matrícula, GET painel |
| /lessons/{id}/progress, /me/notes | PUT progresso, CRUD notas próprias |
| /creator/questions, /creator/quizzes | CRUD versionado |
| /quizzes/{id}/attempts, /attempts/{id}/submit | POST tentativa, envio idempotente |
| /creator/attempts/{id}/grade | POST correção autorizada |
| /paths, /me/certificates, /certificates/verify/{code} | GET trilhas, certificados e verificação mínima pública |
| /challenges, /challenges/{id}/submissions, /submissions/{id} | GET catálogo, POST submissão, GET estado próprio |
| /internal/v1/materials/{id}/access | consulta autenticada para Knowledge/AI; não pública |

Jobs de IA são solicitados via AI; resultados viram rascunhos por importação autorizada e idempotente; não publicar automaticamente. Runner busca jobRef por `/internal/v1/runner/jobs/{jobRef}` com credencial dedicada e expiração; não expor endpoints internos no gateway.

## Fases

- [x] **E01 — Fundação:** Maven, módulos hexagonais mínimos, PostgreSQL/Flyway, auth resource server, outbox/inbox, OpenAPI e ArchUnit. Aceite: build e contratos básicos reais. Implementado em 2026-12-11: `./mvnw clean verify` verde (15 testes; cobertura de linhas 0,94 e branches 0,93). Aceite com banco real pendente: o IT de Flyway (`OutboxMigrationIT`) não executou nesta VM — ver status no README raiz.
- [ ] **E02 — Catálogo e autoria:** categorias, tags, curso, slug, capa, pré-requisitos, objetivos, nível, carga, módulos/aulas ordenáveis, rich text/Markdown/código, blocos, autosave com versão otimista, coautores e publicação/revisão. Aceite: aluno só vê publicado; colaborador sem publish não publica; concorrência não perde edição; conteúdo sanitizado.
- [ ] **E03 — Materiais:** upload direto storage por URL assinada, confirmação de checksum/tamanho, quarentena + scanner, metadados/licenças, vídeo autorizado, legenda/transcrição, download por permissão, atualização e revogação; publicar evento somente após validação e autorização de indexação. Aceite: arquivo em quarentena nunca acessível; BOLA, tamanho, path traversal, MIME divergente, revogação e duplicidade testados.
- [ ] **E04 — Matrícula e aprendizagem:** matrícula grátis, progresso aula/módulo/curso, última posição, conclusão, histórico, anotações/favoritos, dashboard; ações repetidas idempotentes. Aceite: usuário não altera progresso de outro; conteúdo arquivado não abre nova matrícula; regra de acesso de matrículas existentes documentada.
- [ ] **E05 — Creator Studio backend:** painel de autoria, filas de revisão, prévia privada, histórico/restauração como nova revisão, agendamento, métricas agregadas, permissões de colaboradores e status de indexação. Aceite: fluxo completo do rascunho ao publicado, agenda UTC, dados individuais restritos.
- [ ] **E06 — Questões e avaliações:** múltipla escolha, múltiplas respostas, V/F, discursiva, banco, feedback configurável, randomização determinística por tentativa, nota mínima, duração, tentativas, correção automática e manual, rubricas. Aceite: gabarito não vaza antes da política de feedback; prazo/nota calculados no servidor; reenvio não duplica nota; concorrência e edição de questões não alteram tentativas antigas.
- [ ] **E07 — Trilhas e projetos:** trilhas, ordem/pré-requisitos sem ciclos, progresso, entregas e feedback, links de portfólio sem fetch arbitrário. Aceite: pré-requisito e publicação validados; projetos privados protegidos.
- [ ] **E08 — Certificados:** emissão por regra de conclusão, PDF acessível, código aleatório de validação, QR, revogação e compartilhamento opt-in; página pública mínima, sem e-mail ou dados desnecessários. Aceite: conclusão duplicada emite uma vez; certificado revogado identificado; sem emissão para aluno reprovado.
- [ ] **E09 — Desafios:** catálogo original, níveis, tags, enunciado, exemplos, templates por linguagem, casos públicos/ocultos, solução de referência privada, limites e revisão; importação de rascunho IA, versão imutável, fila de submissões, resultado idempotente; validar solução e testes no worker antes de publicar. Aceite: somente habilitar execução quando R04 passar, testes ocultos não vazam, código e resultados isolados por usuário; IA não determina nota final.
- [ ] **E10 — Hardening e relatórios:** busca PostgreSQL FTS, índices, cursor, N+1, concorrência, cache público com invalidação, testes de carga, exportações restritas, migração e restauração. Aceite: cobertura comum, métricas e testes de autorização por recurso.

Eventos: education.course.published.v1, education.material.validated.v1, education.material.revoked.v1, education.course.completed.v1, education.submission.requested.v1; consumir knowledge.document.indexed.v1, ai.generation.completed.v1 e education.submission.evaluated.v1. Não incluir arquivo/código bruto no Kafka. Configuração `EDUCATION_DB_URL`, storage, issuer, Kafka e scanner por ambiente. Build planejado `./mvnw clean verify`, integração PostgreSQL real, testes de versões, estados, outbox, BOLA e tentativas concorrentes.
