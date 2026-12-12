<p align="center"><strong>LearningJ · Education Service</strong></p>
<p align="center"><em>O coração do aprendizado: cursos, materiais, avaliações, trilhas e certificados.</em></p>
<p align="center"><a href="../../README.md">← Voltar ao README principal</a></p>

---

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

## Endpoints v1 implementados (F02)

Prefixo `/api/v1`, exceto internos (`/internal/v1`, com `X-Service-Token`, nunca roteados pelo gateway). Autenticação JWT (issuer OIDC) em todas as rotas, exceto o catálogo público (`GET /courses`, `GET /courses/{slug}`, `GET /categories`, `GET /tags`) e `GET /materials/{id}/file` (autorizado pelo token HMAC da URL). Erros seguem Problem Details (RFC 9457): 400 validação, 401 sem identidade, 403 sem privilégio, 404 para esconder existência, 409 conflito/versão, 413 tamanho, 503 indisponível.

### Catálogo público (E02)

| Método | Rota | Request | Response |
|---|---|---|---|
| GET | /courses?query=&category=&tag=&level=&sort=createdAt\|title\|workloadHours&page=0&size=20 | — | PageResponse `{items, total, page, size}` de CourseSummaryResponse `{id, slug, title, description, level, workloadHours, coverUrl, ownerId, status, version}`; só cursos PUBLISHED |
| GET | /courses/{slug} | — | CourseDetailResponse `{id, slug, title, description, level, workloadHours, coverUrl, categorySlug, ownerId, status, version, objectives[], prerequisites[], tags[{id, slug, name}], modules[{id, title, position, version, lessons[{id, title, position, kind, version, blocks[{id, kind, content, position}]}]}], scheduledAt}` |
| GET | /categories | — | CategoryResponse[] `{id, slug, name}` |
| GET | /tags | — | TagResponse[] `{id, slug, name}` |

### Autoria de cursos (E02)

| Método | Rota | Request | Response |
|---|---|---|---|
| POST | /creator/courses | CreateCourseRequest `{slug, title, description?, level? (BEGINNER\|INTERMEDIATE\|ADVANCED\|ALL), workloadHours?, coverUrl?, categorySlug?, tagSlugs[]?, objectives[]?, prerequisiteIds[]?}`; exige permissão `course:create` (GLOBAL) | 201 + Location, CourseSummaryResponse |
| GET | /creator/courses | — | CourseSummaryResponse[] próprios e colaborativos |
| GET | /creator/courses/{id} | — | CourseDetailResponse (rascunho incluso, só dono/colaborador) |
| PATCH | /creator/courses/{id} | UpdateCourseRequest `{title, description?, level?, workloadHours?, coverUrl?, categorySlug?, tagSlugs[]?, objectives[]?, prerequisiteIds[]?, expectedVersion}`; só DRAFT/IN_REVIEW, versão otimista (409 em versão divergente) | CourseSummaryResponse |
| POST | /creator/courses/{id}/modules | CreateModuleRequest `{title, position?}` | 201 + Location, ModuleResponse `{id, courseId, title, position, version}` |
| PATCH | /creator/courses/{id}/modules/{moduleId} | UpdateModuleRequest `{title, position, expectedVersion}` | ModuleResponse |
| DELETE | /creator/courses/{id}/modules/{moduleId} | — | 204 |
| POST | /creator/courses/{id}/modules/{moduleId}/lessons | CreateLessonRequest `{title, position?, kind? (TEXT\|VIDEO\|CODE)}` | 201 + Location, LessonResponse `{id, moduleId, title, position, kind, version}` |
| PATCH | /creator/courses/{id}/modules/{moduleId}/lessons/{lessonId} | UpdateLessonRequest `{title, position, kind, expectedVersion}` | LessonResponse |
| DELETE | /creator/courses/{id}/modules/{moduleId}/lessons/{lessonId} | — | 204 |
| POST | /creator/courses/{id}/modules/{moduleId}/lessons/{lessonId}/blocks | CreateBlockRequest `{kind (MARKDOWN\|CODE\|VIDEO\|TEXT), content, position?}`; conteúdo sanitizado (remove `<script>/<style>` e tags/atributos perigosos) | 201 + Location, BlockResponse `{id, lessonId, kind, content, position}` |
| PATCH | /creator/courses/{id}/modules/{moduleId}/lessons/{lessonId}/blocks/{blockId} | UpdateBlockRequest `{kind, content, position}` | BlockResponse |
| DELETE | /creator/courses/{id}/modules/{moduleId}/lessons/{lessonId}/blocks/{blockId} | — | 204 |

### Revisão, publicação e colaboradores (E02)

| Método | Rota | Request | Response |
|---|---|---|---|
| GET | /creator/courses/{id}/collaborators | — | CollaboratorResponse[] `{courseId, userId, canEdit, canPublish}` |
| POST | /creator/courses/{id}/collaborators | AddCollaboratorRequest `{userId, canEdit?, canPublish?}`; só o dono | CollaboratorResponse |
| PATCH | /creator/courses/{id}/collaborators/{userId} | UpdateCollaboratorRequest `{canEdit?, canPublish?}`; só o dono | CollaboratorResponse |
| DELETE | /creator/courses/{id}/collaborators/{userId} | — | 204 |
| POST | /creator/courses/{id}/submit-review | — | CourseSummaryResponse (DRAFT → IN_REVIEW) |
| POST | /creator/courses/{id}/review | ReviewRequest `{decision (APPROVE\|REJECT), comment?}`; exige `creator:review` (GLOBAL); REJECT exige parecer e volta a DRAFT | ReviewResponse `{id, courseId, reviewerId, decision, comment, createdAt}` |
| POST | /creator/courses/{id}/publish | — | CourseSummaryResponse (APPROVED → PUBLISHED; emite `education.course.published.v1`) |
| POST | /creator/courses/{id}/archive | — | CourseSummaryResponse (PUBLISHED → ARCHIVED) |
| POST | /creator/courses/{id}/schedule | ScheduleRequest `{publishAt}` (Instant UTC, futuro, só APPROVED) | CourseSummaryResponse |
| GET | /creator/courses/{id}/revisions | — | RevisionResponse[] `{id, courseId, version, title, description, level, workloadHours, coverUrl, createdBy, createdAt}` |
| POST | /creator/courses/{id}/revisions/{version}/restore | — | CourseSummaryResponse (restaura como nova revisão; curso volta a DRAFT) |
| GET | /creator/review-queue | — | CourseSummaryResponse[] (cursos IN_REVIEW; exige `creator:review`) |

Autorização de edição/publicação: dono tem tudo; colaborador local conforme `canEdit`/`canPublish`; concessão `course:edit`/`course:publish` com escopo COURSE no identity-service também vale (`POST /internal/v1/access/check`). Falha no identity nega (fail-closed).

### Materiais (E03)

| Método | Rota | Request | Response |
|---|---|---|---|
| POST | /materials/uploads | InitiateUploadRequest `{courseId, fileName, sizeBytes, mimeType, checksumSha256, license?, indexEligible?}`; MIME em allowlist, tamanho 1–512 MiB, nome sanitizado | 201 + Location, UploadInitiatedResponse `{materialId, storageKey, uploadUrl, expiresAt}` (URL assinada HMAC, 30 min; material fica PENDING_UPLOAD) |
| POST | /materials/{id}/complete | CompleteUploadRequest `{checksumSha256, sizeBytes}`; confere checksum/tamanho declarados | MaterialResponse `{id, courseId, fileName, sizeBytes, mimeType, license, indexEligible, status, createdAt}` (PENDING_UPLOAD → QUARANTINED) |
| POST | /materials/{id}/revoke | — | MaterialResponse (VALIDATED/QUARANTINED → REVOKED; emite `education.material.revoked.v1`) |
| PATCH | /materials/{id} | UpdateMaterialRequest `{license?, indexEligible?}`; não vale para REVOKED | MaterialResponse |
| GET | /creator/courses/{id}/materials | — | MaterialResponse[] |
| GET | /materials/{id}/download | — | DownloadResponse `{downloadUrl, expiresAt}` (URL `/materials/{id}/file?token=...`, 15 min; só VALIDATED; dono/colaborador ou aluno com matrícula ativa em curso publicado) |
| GET | /materials/{id}/file?token= | token HMAC | 302 para a URL do storage (sem JWT; o token é a autorização) |

Interno (serviço, `X-Service-Token`): `POST /internal/v1/materials/{id}/scan` com ScanRequest `{verdict (CLEAN\|INFECTED), details?}` — CLEAN → VALIDATED (emite `education.material.validated.v1`), INFECTED → REJECTED; `GET /internal/v1/materials/{id}/access` → MaterialAccessResponse `{materialId, status, indexEligible, storageKey?, checksumSha256?}` (storageKey/checksum só quando VALIDATED, para Knowledge/AI). Arquivo em QUARANTINED nunca é servido.

### Matrícula e aprendizagem (E04)

| Método | Rota | Request | Response |
|---|---|---|---|
| POST | /courses/{id}/enrollments | — | 201 + Location, EnrollmentResponse `{userId, courseId, courseSlug, courseTitle, status, enrolledAt, completedAt?, progressPercent, lastLessonId?}`; só curso PUBLISHED (409 caso contrário); matrícula existente ativa é devolvida sem duplicar |
| DELETE | /courses/{id}/enrollments | — | 204 (ACTIVE → CANCELLED) |
| GET | /me/enrollments | — | EnrollmentResponse[] |
| PUT | /lessons/{id}/progress | UpdateProgressRequest `{positionSeconds, completed?}`; exige matrícula ativa; idempotente | ProgressResponse `{userId, lessonId, courseId, positionSeconds, completed, updatedAt}`; concluir a última aula marca o curso concluído (emite `education.course.completed.v1` uma vez) |
| GET | /lessons/{id}/progress | — | ProgressResponse |
| POST | /me/notes | CreateNoteRequest `{lessonId, content}` (≤ 5000 caracteres); exige matrícula ativa na aula | 201 + Location, NoteResponse `{id, lessonId, content, createdAt, updatedAt}` |
| GET | /me/notes | — | NoteResponse[] |
| PATCH | /me/notes/{id} | UpdateNoteRequest `{content}`; só o dono | NoteResponse |
| DELETE | /me/notes/{id} | — | 204 |
| POST | /me/bookmarks | BookmarkRequest `{lessonId}`; exige matrícula ativa | 201 |
| DELETE | /me/bookmarks/{lessonId} | — | 204 |
| GET | /me/bookmarks | — | UUID[] (aulas favoritadas) |

### Creator Studio (E05)

| Método | Rota | Request | Response |
|---|---|---|---|
| GET | /creator/dashboard | — | DashboardResponse `{draft, inReview, approved, published, archived, pendingReviews, totalEnrollments, totalCompletions, recentCourses[{id, slug, title, status}]}` (só cursos do ator) |
| GET | /creator/courses/{id}/preview | — | CourseDetailResponse completo, inclusive rascunho (dono/colaborador) |
| GET | /creator/courses/{id}/metrics | — | MetricsResponse `{courseId, enrollments, activeEnrollments, completions, averageProgressPercent, lessons, materialsValidated, materialsQuarantined}` |
| GET | /creator/courses/{id}/index-status | — | IndexStatusResponse[] `{materialId, fileName, status, indexEligible, indexStatus}` (`PENDING_INDEX` quando VALIDATED + elegível, `REVOKED`, senão `NOT_ELIGIBLE`) |

### Questões e avaliações (E06)

Gabarito (`correct`) vive só no banco e nas respostas do criador; a visão do aluno nunca inclui `correct` (o campo é omitido no JSON). Questão versionada: editar cria nova versão; o quiz fixa a versão da questão e tentativas antigas não mudam. Randomização determinística por tentativa (seed = quiz + aluno + nº da tentativa). Prazo e nota calculados no servidor; envio após o prazo é aceito e sinalizado com `late`. Reenvio idempotente: tentativa já enviada é devolvida sem recalcular nem duplicar nota. Correção automática (escolha única/V/F: tudo ou nada; múltiplas respostas: parcial com penalidade por erro; discursiva: sem nota automática, fica `SUBMITTED` até a correção manual). Nota total ponderada por pontos; `passed` = nota ≥ `passingScore`.

| Método | Rota | Request | Response |
|---|---|---|---|
| POST | /creator/courses/{id}/questions | CreateQuestionRequest `{title, statement, type (SINGLE_CHOICE\|MULTIPLE_CHOICE\|TRUE_FALSE\|ESSAY), options[{text, correct, position}]}` | 201 + Location, QuestionResponse `{id, courseId, title, type, currentVersion, statement, options[{id, text, correct, position}]}` (criador, com gabarito) |
| GET | /creator/courses/{id}/questions | — | QuestionResponse[] |
| GET | /creator/questions/{id} | — | QuestionResponse |
| PATCH | /creator/questions/{id} | UpdateQuestionRequest `{title?, statement?, options?}`; cria nova versão | QuestionResponse |
| POST | /creator/courses/{id}/quizzes | CreateQuizRequest `{title, description?, passingScore? (0–100, padrão 60), durationMinutes?, maxAttempts?, feedbackPolicy? (NONE\|SCORE_ONLY\|FULL, padrão SCORE_ONLY)}` | 201 + Location, QuizResponse `{id, courseId, title, description, passingScore, durationMinutes, maxAttempts, feedbackPolicy, status, questions[]}` |
| GET | /creator/courses/{id}/quizzes | — | QuizResponse[] |
| GET | /creator/quizzes/{id} | — | QuizResponse (criador) |
| POST | /creator/quizzes/{id}/questions | `{questionId, points}`; fixa a versão atual da questão; só DRAFT | QuizResponse |
| POST | /creator/quizzes/{id}/publish | —; exige ao menos uma questão | QuizResponse |
| POST | /creator/quizzes/{id}/rubrics | CreateRubricRequest `{title, criteria[{title, maxScore, description?}]}` | 201 + Location, RubricResponse `{id, quizId, title, criteria[{id, title, maxScore, description}]}` |
| GET | /creator/quizzes/{id}/rubrics | — | RubricResponse[] |
| GET | /creator/quizzes/{id}/attempts | — | AttemptResponse[] (criador) |
| GET | /creator/attempts/{id} | — | AttemptResponse (criador) |
| POST | /creator/attempts/{id}/grade | GradeAttemptRequest `{scores[{questionId, score (0–1), feedback?}], rubricScores?, feedback?}`; só após envio | AttemptResponse (criador) |
| GET | /creator/attempts/{id}/grade | — | GradeResponse `{attemptId, graderId, score, passed, feedback, rubricScores, gradedAt}` |
| GET | /quizzes/{id} | — | QuizSummaryResponse `{id, courseId, title, description, passingScore, durationMinutes, maxAttempts, feedbackPolicy, status, questionCount}` (sem questões, sem gabarito) |
| POST | /quizzes/{id}/attempts | —; exige quiz PUBLISHED e matrícula ativa; respeita `maxAttempts` | 201 + Location, AttemptResponse |
| GET | /attempts/{id} | — | AttemptResponse `{id, quizId, attemptNumber, status, startedAt, submittedAt?, score?, passed?, late, manualPending, questions[{questionId, position, points, statement, type, options[{id, text, position}]}], answers[{questionId, selectedOptionIds, answerText, correct?, score?, feedback?}]}`; `correct`/`score` por questão só com FULL após correção; nota total só com SCORE_ONLY ou FULL após correção |
| POST | /attempts/{id}/submit | SubmitAttemptRequest `{answers[{questionId, selectedOptionIds?, answerText?}]}`; idempotente | AttemptResponse |

### Trilhas e projetos (E07)

| Método | Rota | Request | Response |
|---|---|---|---|
| GET | /paths | — | PathResponse[] `{id, title, description, ownerId, status, createdAt}` (só PUBLISHED) |
| GET | /paths/{id} | — | PathResponse (rascunho só do dono) |
| GET | /paths/{id}/courses | — | PathCourseResponse[] `{courseId, position, prerequisiteCourseId?}` |
| GET | /paths/{id}/progress | — | PathProgressResponse `{pathId, title, overallPercent, courses[{courseId, courseTitle, enrolled, completed, progressPercent}]}` |
| POST | /paths/{id}/projects | SubmitProjectRequest `{title, description?, portfolioUrl}`; exige ao menos um curso da trilha concluído; URL só validada por formato (https, sem rede local) — o servidor nunca busca a URL | 201 + Location, ProjectSubmissionResponse `{id, pathId, userId, title, description, portfolioUrl, status, feedback?, submittedAt, reviewedAt?}` |
| POST | /creator/paths | CreatePathRequest `{title, description?}` | 201 + Location, PathResponse |
| PATCH | /creator/paths/{id} | CreatePathRequest; só DRAFT | PathResponse |
| POST | /creator/paths/{id}/publish | —; exige cursos publicados | PathResponse |
| POST | /creator/paths/{id}/courses | `{courseId, prerequisiteCourseId?}`; pré-requisito deve ser curso da trilha e sem ciclo | 201 + Location, PathCourseResponse |
| DELETE | /creator/paths/{id}/courses/{courseId} | —; só DRAFT; não se for pré-requisito | 204 |
| GET | /creator/paths/{id}/projects | —; só o dono | ProjectSubmissionResponse[] |
| POST | /creator/paths/{id}/projects/{submissionId}/feedback | `{feedback?}` | ProjectSubmissionResponse (`REVIEWED`) |

### Certificados (E08)

Regra de emissão: matrícula concluída e, havendo quizzes no curso, todos com ao menos uma tentativa aprovada. Um certificado por aluno/curso (UNIQUE + `ON CONFLICT DO NOTHING`; conclusão duplicada devolve o existente). PDF real gerado no servidor (OpenPDF 3.0.7) com QR (ZXing 3.5.3) para a verificação pública. Código aleatório de 12 caracteres (alfabeto sem ambiguidade). Verificação pública mínima: sem autenticação, sem e-mail; o título do curso só aparece com compartilhamento opt-in (`shared`).

| Método | Rota | Request | Response |
|---|---|---|---|
| GET | /me/certificates | — | CertificateResponse[] `{id, userId, courseId, courseTitle, courseSlug, code, status, shared, issuedAt, revokedAt?}` |
| GET | /me/certificates/{id} | — | CertificateResponse |
| GET | /me/certificates/{id}/download | — | `application/pdf` (anexo `certificado-{id}.pdf`) |
| POST | /me/certificates/{id}/share | `{shared}` | CertificateResponse |
| POST | /creator/certificates/{id}/revoke | `{reason?}`; só quem pode editar o curso | CertificateResponse (`REVOKED`) |
| GET | /certificates/verify/{code} | —; público, sem autenticação | VerificationResponse `{code, valid, status (ACTIVE\|REVOKED\|NOT_FOUND), courseTitle?, issuedAt?, shared}` |

### Materiais do aluno (F03)

| Método | Rota | Request | Response |
|---|---|---|---|
| GET | /courses/{id}/materials | —; curso publicado ou visível ao ator; só materiais VALIDATED | MaterialResponse[] |

Eventos de saída (outbox transacional; publicação para o Kafka ainda não ligada): `education.course.published.v1`, `education.material.validated.v1`, `education.material.revoked.v1`, `education.course.completed.v1`. Configuração: `IDENTITY_SERVICE_URL`, `INTERNAL_SERVICE_TOKEN`, `EDUCATION_STORAGE_BASE_URL`, `EDUCATION_URL_SIGNING_SECRET`, `EDUCATION_PUBLICATION_CHECK_DELAY_MS` (verificador de publicações agendadas), `EDUCATION_PUBLIC_BASE_URL` (base pública usada no QR do certificado; padrão `http://localhost:8080`).

## Fases

- [x] **E01 — Fundação:** Maven, módulos hexagonais mínimos, PostgreSQL/Flyway, auth resource server, outbox/inbox, OpenAPI e ArchUnit. Aceite: build e contratos básicos reais. Implementado em 2026-12-11: `./mvnw clean verify` verde (15 testes; cobertura de linhas 0,94 e branches 0,93). Aceite com banco real pendente: o IT de Flyway (`OutboxMigrationIT`) não executou nesta VM — ver status no README raiz.
- [x] **E02 — Catálogo e autoria:** categorias, tags, curso, slug, capa, pré-requisitos, objetivos, nível, carga, módulos/aulas ordenáveis, rich text/Markdown/código, blocos, autosave com versão otimista, coautores e publicação/revisão. Aceite: aluno só vê publicado; colaborador sem publish não publica; concorrência não perde edição; conteúdo sanitizado. Implementado em 2026-12-11: `./mvnw -o -pl education-service -am verify` verde (202 testes no módulo; cobertura de linhas 0,89 e branches 0,73). Aceite com banco real pendente: o IT de Flyway (`OutboxMigrationIT`) não executou nesta VM.
- [x] **E03 — Materiais:** upload direto storage por URL assinada, confirmação de checksum/tamanho, quarentena + scanner, metadados/licenças, vídeo autorizado, legenda/transcrição, download por permissão, atualização e revogação; publicar evento somente após validação e autorização de indexação. Aceite: arquivo em quarentena nunca acessível; BOLA, tamanho, path traversal, MIME divergente, revogação e duplicidade testados. Implementado em 2026-12-11, mesmo build verde acima. Upload aponta para `EDUCATION_STORAGE_BASE_URL` configurado; o scanner real ainda não está ligado (o veredicto chega via endpoint interno de scan) e a transcrição/legenda não foi implementada nesta fase. Validação viva com storage/scanner reais pendente.
- [x] **E04 — Matrícula e aprendizagem:** matrícula grátis, progresso aula/módulo/curso, última posição, conclusão, histórico, anotações/favoritos, dashboard; ações repetidas idempotentes. Aceite: usuário não altera progresso de outro; conteúdo arquivado não abre nova matrícula; regra de acesso de matrículas existentes documentada. Implementado em 2026-12-11, mesmo build verde acima. Regra de acesso: matrícula existente permanece válida para leitura do progresso mesmo após o curso sair de PUBLISHED, mas nova matrícula exige curso PUBLISHED; download de material exige matrícula ativa e curso publicado.
- [x] **E05 — Creator Studio backend:** painel de autoria, filas de revisão, prévia privada, histórico/restauração como nova revisão, agendamento, métricas agregadas, permissões de colaboradores e status de indexação. Aceite: fluxo completo do rascunho ao publicado, agenda UTC, dados individuais restritos. Implementado em 2026-12-11, mesmo build verde acima. O status de indexação é derivado localmente (VALIDATED + elegível → `PENDING_INDEX`); a confirmação do Knowledge (`knowledge.document.indexed.v1`) chega na F04.
- [x] **E06 — Questões e avaliações:** múltipla escolha, múltiplas respostas, V/F, discursiva, banco, feedback configurável, randomização determinística por tentativa, nota mínima, duração, tentativas, correção automática e manual, rubricas. Aceite: gabarito não vaza antes da política de feedback; prazo/nota calculados no servidor; reenvio não duplica nota; concorrência e edição de questões não alteram tentativas antigas. Implementado em 2026-12-11: `./mvnw -o -Dmaven.repo.local=/home/hatch/.m2/repository -pl education-service -am verify` verde (292 testes no módulo; cobertura de linhas 0,845 e branches 0,706). Questão versionada (edição cria nova versão; quiz fixa a versão), reenvio idempotente, prazo/nota no servidor, gabarito só no DTO do criador. Contrato em `education-service/src/main/resources/openapi.yaml` e migração `V4__f03_assessment_paths_certificates.sql`.
- [x] **E07 — Trilhas e projetos:** trilhas, ordem/pré-requisitos sem ciclos, progresso, entregas e feedback, links de portfólio sem fetch arbitrário. Aceite: pré-requisito e publicação validados; projetos privados protegidos. Implementado em 2026-12-11, mesmo build verde acima. Pré-requisito validado com guarda de ciclo; entrega exige ao menos um curso da trilha concluído; URL de portfólio só validada por formato (https, sem rede local/privada) e nunca buscada pelo servidor; entregas e feedback só visíveis ao dono da trilha.
- [x] **E08 — Certificados:** emissão por regra de conclusão, PDF acessível, código aleatório de validação, QR, revogação e compartilhamento opt-in; página pública mínima, sem e-mail ou dados desnecessários. Aceite: conclusão duplicada emite uma vez; certificado revogado identificado; sem emissão para aluno reprovado. Implementado em 2026-12-11, mesmo build verde acima. Emissão na conclusão da matrícula (LearningService → CertificateService; falha de emissão não desfaz a conclusão); exige todos os quizzes do curso aprovados quando houver; PDF real gerado no servidor (OpenPDF 3.0.7 + ZXing 3.5.3, versões fixadas); verificação pública sem autenticação e sem e-mail. Limitação conhecida: o PDF identifica o aluno pelo ID interno (o nome de exibição vive no identity-service e ainda não é consultado); validação viva com PostgreSQL real pendente (o IT de Flyway `OutboxMigrationIT` não executou nesta VM).
- [ ] **E09 — Desafios:** catálogo original, níveis, tags, enunciado, exemplos, templates por linguagem, casos públicos/ocultos, solução de referência privada, limites e revisão; importação de rascunho IA, versão imutável, fila de submissões, resultado idempotente; validar solução e testes no worker antes de publicar. Aceite: somente habilitar execução quando R04 passar, testes ocultos não vazam, código e resultados isolados por usuário; IA não determina nota final.
- [ ] **E10 — Hardening e relatórios:** busca PostgreSQL FTS, índices, cursor, N+1, concorrência, cache público com invalidação, testes de carga, exportações restritas, migração e restauração. Aceite: cobertura comum, métricas e testes de autorização por recurso.

Eventos: education.course.published.v1, education.material.validated.v1, education.material.revoked.v1, education.course.completed.v1, education.submission.requested.v1; consumir knowledge.document.indexed.v1, ai.generation.completed.v1 e education.submission.evaluated.v1. Não incluir arquivo/código bruto no Kafka. Configuração `EDUCATION_DB_URL`, storage, issuer, Kafka e scanner por ambiente. Build planejado `./mvnw clean verify`, integração PostgreSQL real, testes de versões, estados, outbox, BOLA e tentativas concorrentes.
