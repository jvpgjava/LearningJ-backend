<p align="center"><strong>LearningJ · Identity Service</strong></p>
<p align="center"><em>Quem você é na plataforma: perfil, papéis e organizações, com o Keycloak cuidando das credenciais.</em></p>
<p align="center"><a href="../../README.md">← Voltar ao README principal</a></p>

---

[Arquitetura e critérios comuns](../../README.md). Java 27, Spring Boot, PostgreSQL, Flyway, Kafka, Keycloak. Porta 8081. Dono dos perfis e autorizações de negócio; Keycloak é dono de credenciais e sessões OIDC. Não implementar outro servidor OAuth nem armazenar senhas na aplicação.

## Módulos e dados

`profile`, `access`, `organization`, `invitation`, `audit`, todos hexagonais. Tabelas: user_profile (unique issuer+subject), role, permission, role_permission, grant (subject, role, scope_type, scope_id, starts_at, expires_at, revoked_at), creator_application, organization, membership, invitation (hash do token), audit_entry, outbox, inbox. Índices por usuário/escopo/status, optimistic locking, unicidade de concessão ativa. Auditoria append-only com retenção e acesso restrito.

Roles padrão: STUDENT, TEACHER, RESEARCHER, AUTHOR, MENTOR, REVIEWER, MODERATOR, CONTENT_MANAGER, THEME_MANAGER, ORGANIZATION_ADMIN, ADMIN, SUPER_ADMIN. Roles são conjuntos editáveis de permissões; identificadores estáveis e catálogo de ações reconhecidas pelos serviços. Não permitir que UI invente ações executáveis. Escopos GLOBAL, ORGANIZATION, COURSE, TEAM. Revogação explícita e expiração. Permissões de curso como `course:create`, `course:edit`, `course:publish`, `material:upload`, `assessment:manage`, `research:publish`, `theme:publish`, `role:assign`; publicar e aprovar são distintos. Cada domínio valida propriedade/estado de recursos em seu próprio banco. ADMIN não ganha implicitamente acesso a documentos privados.

## Contratos iniciais

| Método | Rota | Política |
|---|---|---|
| GET/PATCH | /api/v1/me | próprio perfil; DTO com campos editáveis; GET devolve `email` (claim do JWT) e `roles` (roleCodes dos grants ativos); sem campo `bio`; PATCH aceita só `{displayName}` e ignora campos desconhecidos |
| GET | /api/v1/me/permissions | permissões efetivas para UI, não prova de autorização |
| POST | /api/v1/me/logout | revoga o JTI do access token (204); sem JTI, 400 |
| GET | /api/v1/me/export | exportação dos dados do usuário |
| POST | /api/v1/me/delete | exclusão da própria conta (202) |
| GET | /api/v1/admin/users | listagem paginada; exige `user:manage` global |
| GET | /api/v1/admin/audit | trilha de auditoria; exige `audit:read` global |
| POST/GET | /api/v1/creator-applications | próprio pedido / fila de revisor |
| POST | /api/v1/creator-applications/{id}/decision | revisor autorizado, sem autoaprovação |
| GET/POST/PATCH | /api/v1/admin/roles | gestão de roles, delegação limitada |
| POST | /api/v1/admin/grants | atribuição auditada e escopada; exige `role:assign` global no controller (defesa em profundidade) e delegação no serviço (sem autoatribuição, rank) |
| DELETE | /api/v1/admin/grants/{id} | revogação imediata |
| GET/POST | /api/v1/organizations | visibilidade / criação autorizada |
| POST | /api/v1/organizations/{id}/invitations | gestor da instituição |
| POST | /api/v1/invitations/accept | destinatário, token único |
| POST | /internal/v1/access/check | serviço autenticado, ator verificável, ação/escopo |

Login, cadastro e reset por fluxos OIDC do Keycloak, não endpoints de senha customizados. `access/check` retorna decisão, revision e expiração; nega por padrão e não concede acesso ao objeto sem checagem pelo dono. Eventos identity.user.registered.v1 e identity.access.changed.v1.

## Fases (em ordem)

- [x] **ID01 — Fundação:** criar módulo Maven, perfis explícitos, Flyway, Problem Details, health privado, ArchUnit e pipeline. Aceite: `./mvnw clean verify` com banco real, arquitetura sem dependência de adapters. Implementado em 2026-12-11: `./mvnw clean verify` verde (15 testes; cobertura de linhas 0,93 e branches 0,88). Aceite com banco real pendente: o IT de Flyway (`OutboxMigrationIT`, outbox/inbox) não executou nesta VM — ver status no README raiz.
- [x] **ID02 — OIDC e perfil:** realm e clients separados web confidential / mobile public PKCE / serviços, login/registro/verificação/reset/MFA, sincronização idempotente de perfil no primeiro acesso autenticado; bloquear conta suspensa; logout/revogação. Aceite: JWT inválido, issuer/audience incorretos, expirado, sessão revogada e enumeração testados; sem segredos no repositório. Implementado em 2026-12-11: `keycloak/realm-learningj.json` (realm `learningj`, clients `learningj-web`/`learningj-mobile`/`learningj-services`; segredos são placeholders `CHANGE-ME-BEFORE-IMPORT`), migração V2, `MeController` (GET/PATCH `/api/v1/me`, GET `/api/v1/me/permissions`), `RevocationAwareJwtDecoder`, `ProfileGateFilter` (conta suspensa/excluída bloqueada), revogação de token. Verificado: `./mvnw -pl identity-service -am verify` verde (198 testes; linhas 89,1%, branches 74,1%). Pendente de ambiente real: fluxos OIDC no Keycloak, PostgreSQL/Flyway V2 e ITs (`IdentitySchemaIT`, `OutboxMigrationIT`, com `learningj.it.enabled=true`).
- [x] **ID03 — RBAC granular:** catálogo, role, grants com validade, decisão autoritativa, hierarquia de delegação, APIs administrativas e matriz de testes. Aceite: estudante não se promove; professor A não atua no curso B; grants expirados/revogados negados; tentativa concorrente não duplica grant. Implementado em 2026-12-11: catálogo com 16 permissões e 12 roles seed, `POST /internal/v1/access/check` (nega por padrão, com `revision` e expiração), grants com `starts_at`/`expires_at`/`revoked_at`, `DelegationPolicy`, APIs `/api/v1/admin/roles` e `/api/v1/admin/grants`, unicidade de concessão ativa. Verificado nos 198 testes do identity-service (casos de negação, expiração, revogação e delegação). Pendente: teste de concorrência real contra PostgreSQL.
- [x] **ID04 — Criadores e instituições:** pedidos de professor/pesquisador/autor, fila de revisão, justificativa, convite com expiração, escopos, grupos/equipes, aprovação/rejeição/revogação, notificação por evento. Aceite: convite reutilizado, autoaprovação e acesso entre organizações negados; perfil público não expõe documentos comprobatórios. Implementado em 2026-12-11: `CreatorApplicationController` (pedido/decisão, sem autoaprovação), `OrganizationController` (organizações, memberships, convites), token de convite com hash SHA-256 e expiração (nunca em claro), evento `identity.access.changed.v1` via outbox. Verificado nos 198 testes do identity-service. Pendente: consumo do evento por outros serviços e envio de notificação.
- [x] **ID05 — Auditoria e privacidade:** audit log de mudanças, trilha de decisão, paginação de usuários, filtros allowlist, exportação/exclusão/suspensão, processo idempotente entre serviços; retenção e minimização. Aceite: auditoria sem token/senha, acesso apenas autorizado, exclusão testada e contas suspensas não acessam recursos protegidos. Implementado em 2026-12-11: `audit_entry` append-only (≤1024 caracteres), `UserAdminController` (listagem paginada com filtros allowlist, exportação, exclusão, suspensão), `PrivacyService`, trilha de decisão do `access/check`. Verificado nos 198 testes do identity-service. Pendente: retenção/expurgo e validação contra PostgreSQL real.
- [x] **F01.1 — Correção de contratos (perfil/admin):** `GET /api/v1/me` (e `PATCH`) devolvem `email` do claim `email` do JWT (omitido quando o IdP não o fornece; o perfil sincronizado não guarda email) e `roles` com os roleCodes dos grants ativos do usuário, ordenados (globais e escopados; o detalhe por escopo está em `/me/permissions`). Não existe campo `bio`: `PATCH /me` aceita só `{displayName}` e ignora campos desconhecidos (padrão Jackson, sem `FAIL_ON_UNKNOWN_PROPERTIES` global). `POST /api/v1/admin/grants` exige `role:assign` global no controller, mesmo padrão do `RoleAdminController` — defesa em profundidade; o serviço já verificava a delegação (`DelegationPolicy`: `role:assign`, sem autoatribuição, rank), e `SystemGrantUseCase.grant()` (sem checagem, para fluxos internos) só é alcançável por `DecideCreatorApplicationService` (exige `creator:review`, sem autoaprovação) e `AcceptInvitationService` (exige token de convite válido) — nenhum controller o expõe; não há bootstrap/seed de grants via HTTP (o primeiro ADMIN continua via grant direto no banco). Concessões escopadas via HTTP passam a exigir `role:assign` global. Verificado: `./mvnw -o -pl identity-service -am verify` verde (200 testes). Pendente de ambiente real: validação contra PostgreSQL/Keycloak reais.
- [ ] **ID06 — Hardening:** testes reais OIDC, concorrência, revogação sob falha, timeout, cobertura e carga. Aceite: gates comuns e evidências de autorização negativa em todas as operações.

## Execução e qualidade

Configurar `SPRING_PROFILES_ACTIVE`, `IDENTITY_DB_URL`, credenciais de banco, `OIDC_ISSUER_URI`, audiences, Kafka e parâmetros de timeout por ambiente; valores reais fora do Git. `./mvnw clean verify` e `./mvnw spring-boot:run` são comandos planejados até existir projeto. Testar domain/usecases com JUnit, adapters com PostgreSQL, Kafka e Keycloak reais (sem Docker), contratos de autorização e integração gateway. Fases ID01–ID05 implementadas; ID06 pendente.
