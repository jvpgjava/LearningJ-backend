<p align="center"><strong>LearningJ · Community Service</strong></p>
<p align="center"><em>A vida social do LearningJ: feed, blog, fórum e moderação (fundação pronta, F06 a caminho).</em></p>
<p align="center"><a href="../../README.md">← Voltar ao README principal</a></p>

---

[Arquitetura e critérios comuns](../../README.md). Porta 8083. Serviço modular hexagonal: rede social, blog, fórum, moderação, notificações, gamificação e temas. Não duplicar perfis autoritativos do Identity ou cursos do Education; manter projeções mínimas e links por IDs.

## Módulos e modelo

`social` (post, post_revision, reaction, comment, follow, block, saved_post, feed_projection); `blog` (article, article_revision, coauthor, editorial_review, tag, citation); `forum` (group, membership, topic, reply, accepted_answer); `moderation` (report, moderation_case, action, appeal); `notification` (notification, delivery, preference); `gamification` (xp_ledger, achievement, user_achievement, study_goal); `theme` (theme, theme_version, theme_schedule, campaign, user_preference). Outbox/inbox e índices de cursor, unicidade de reação/follow/XP por evento. Conteúdos DRAFT/REVIEW/PUBLISHED/REMOVED e visibilidade pública/privada/grupo. Bloqueio afeta feed, comentários e mensagens. Moderação com recurso e auditoria; IA auxilia, humano decide casos relevantes.

## APIs v1

| Prefixo /api/v1 | Recursos |
|---|---|
| /feed, /posts, /posts/{id}/comments | feed cursor, criação/edição/remoção, comentários |
| /posts/{id}/reactions, /users/{id}/follow, /users/{id}/block | operações idempotentes |
| /articles, /articles/{slug}, /creator/articles | leitura publicada, criação e revisão |
| /groups, /groups/{id}/topics, /topics/{id}/replies | fóruns e resposta aceita |
| /reports, /admin/moderation/cases | denúncia e decisão escopada |
| /me/notifications, /me/notification-preferences | leitura e preferências |
| /me/achievements, /me/goals | gamificação privada, compartilhamento opt-in |
| /themes/active, /admin/themes, /admin/themes/{id}/versions | consulta pública e CRUD/versionamento autorizado |
| /admin/themes/{id}/publish, /schedule, /rollback | transições e agenda |

## Fases

- [x] **C01 — Fundação:** módulos hexagonais, Flyway, outbox/inbox, segurança, projeções de identidade e contratos. Aceite: build e teste de consumo duplicado. Implementado em 2026-12-11: `./mvnw clean verify` verde (13 testes; cobertura de linhas 0,94 e branches 0,90). Aceite com banco real pendente: o IT de Flyway (`OutboxMigrationIT`) não executou nesta VM — ver status no README raiz.
- [ ] **C02 — Rede social:** perfis públicos mínimos, seguir, feed cronológico por cursor, post de texto/código/imagens autorizadas, comentários, reações, salvar, compartilhar curso/certificado com opt-in; bloquear e silenciar. Aceite: conteúdo privado, bloqueado ou removido não aparece em feed/paginação/cache; XSS e BOLA negativos; não criar ranking de atenção por padrão.
- [ ] **C03 — Blog e pesquisa:** editor Markdown/rich text, LaTeX renderizado com modo seguro, código, DOI/BibTeX como texto, coautoria, revisão, publicação, agendamento, SEO, versão e licença. Aceite: rascunhos privados, autores não alteram publicação alheia, links sanitizados, distinção de revisão editorial e peer review; indexação de artigo só se autorizado, com novo contrato acordado com Knowledge.
- [ ] **C04 — Fóruns e comunidade:** grupos de estudo, fóruns por curso, tópicos, respostas, marcar solução, busca, eventos/mentorias opcionais, mensagens privadas só após moderação/controles de bloqueio. Aceite: grupo privado e conversa só para membros; spam limitado, bloqueio aplicado.
- [ ] **C05 — Moderação:** denúncias de post/comentário/curso referenciado, fila de moderadores, ação proporcional, motivo, recurso, histórico, regras de visibilidade e segurança; revisão humana, sem IA banir automaticamente. Aceite: denúncias não vazam identidade; ações administrativas auditadas; remover conteúdo invalida cache/feed.
- [ ] **C06 — Notificações:** in-app, e-mail assíncrono, preferências e opt-out, digest, lembretes, deduplicação, retry e DLT; push mobile via FCM/APNs depois de credenciais. Aceite: evento duplicado não gera duplicata; usuário não acessa notificações alheias; falha de SMTP não bloqueia matrícula.
- [ ] **C07 — Gamificação:** ledger de XP idempotente, níveis, medalhas, metas, streak com timezone IANA e regra de calendário, rankings opt-in; sem penalizar pausas. Aceite: reprocessamento não duplica XP; ocultação de ranking respeitada.
- [ ] **C08 — Temas:** design tokens tipados (cores, tipografia allowlist, spacing, radius, assets, motion), claro/escuro, Natal, Ano Novo, Festa Junina, Halloween, campanhas; criar/importar/exportar JSON com schema, preview, versões, agenda UTC com timezone de exibição, prioridade e desempate determinístico, rollback, tema base fallback. Nunca aceitar CSS/JS/HTML arbitrário ou URL remota livre. Preferência usuário para desativar tema sazonal/reduzir movimento. Aceite: contraste WCAG, import inválido rejeitado, rollback e agenda concorrente testados; web/mobile renderizam mesmo contrato.
- [ ] **C09 — Hardening:** consultas indexadas, FTS, limites antiabuso, testes de concorrência, segurança e carga. Aceite: gates comuns, feed e temas não vazam informação privada.

Eventos consumidos: identity.user.registered.v1, identity.access.changed.v1, education.course.published.v1, education.course.completed.v1; publicar community.theme.published.v1; adicionar eventos somente com contrato versionado. Configuração `COMMUNITY_DB_URL`, Kafka, SMTP, issuer, storage. Build planejado `./mvnw clean verify` sem Docker, PostgreSQL/Kafka reais e testes de sanitização, ACL, moderação, duplicidade e agendamento.
