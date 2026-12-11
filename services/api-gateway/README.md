# API Gateway / BFF

[Arquitetura e critérios comuns](../../README.md). Porta 8080. Java 27/Spring Boot 4.2/Spring Cloud Gateway 2026.0 WebFlux, Spring Security, Redis. Inspirado nos controles de admissão do gateway Énóis, não em seu código Go. Gateway técnico sem domínio de negócio; organização por responsabilidades e portas/adapters onde houver política real, sem arquitetura cerimonial. Nginx termina TLS e encaminha para gateway. OIDC do Keycloak tem hostname público próprio; admin Keycloak é privado.

## Rotas explícitas

| Prefixo público | Destino |
|---|---|
| /api/v1/me (perfil/permissões), /creator-applications, /organizations, /invitations, /admin/roles, /admin/grants | Identity (todos com prefixo /api/v1) |
| /api/v1/courses, /creator/courses, /creator/questions, /creator/quizzes, /materials (exceto status/reindex), /lessons, /quizzes, /attempts, /paths, /certificates, /challenges, /submissions, /me/enrollments, /me/notes, /me/certificates | Education |
| /api/v1/feed, /posts, /users/{id}/follow ou block, /articles, /creator/articles, /groups, /topics, /reports, /admin/moderation, /me/notifications, /me/notification-preferences, /me/achievements, /me/goals, /themes, /admin/themes | Community |
| /api/v1/materials/{id}/index-status, /creator/materials/{id}/reindex | Knowledge |
| /api/v1/ai, /admin/ai | AI |
| /bff/login, /bff/logout, /bff/session, /bff/csrf | Gateway / OIDC |

Todos os caminhos abreviados acima estão sob /api/v1. Gerar lista de métodos e padrões exatos a partir dos contratos, não encaminhar árvore ampla /admin/**, /me/** ou /creator/** a um único serviço. Rotas desconhecidas negadas. Nenhuma rota /internal/**, /actuator/** ou Swagger interno pública. Versionar controllers técnicos em web/v1 quando houver endpoint /api/v1; BFF é contrato de sessão separado. Path traversal, encoded slash ambíguo, headers duplicados e métodos não permitidos rejeitados. Não usar destino fornecido pelo cliente.

## Fases

- [x] **G01 — Fundação:** Maven/BOM, Gateway WebFlux, routes estáticas por ambiente, health privado, OpenAPI dos serviços, testes de roteamento. Aceite: caminhos públicos certos, internos/ambíguos negados, sem lógica de negócio. Implementado em 2026-12-11: `./mvnw clean verify` verde (4 testes de rotas; 41 rotas estáticas). No Spring Cloud Gateway 5.1 o prefixo de rotas é `spring.cloud.gateway.server.webflux` (o prefixo antigo `spring.cloud.gateway` é ignorado) e o starter é `spring-cloud-starter-gateway-server-webflux`. Pendente: os testes de proxy real (`RouteProxyIT`) não executaram nesta VM — ver status no README raiz.
- [ ] **G02 — Autenticação:** BFF OAuth2 login/logout, cookie Secure/HttpOnly/SameSite, CSRF, Redis session; bearer mobile OAuth2 resource server com issuer/audience; token relay/exchange com escopo mínimo; headers de identidade do cliente removidos. Aceite: sessão, logout, expiração, CSRF, token inválido e spoofing testados. Nunca enviar access/refresh token ao JS.
- [ ] **G03 — Admissão:** Redis rate limits distribuídos por IP/subject/rota, quotas de login, upload, IA, código, limite de body, conexões e concorrência, filas limitadas, timeout de conexão/leitura/total por rota; 429 Retry-After, 413/503/504. IP somente de proxies confiáveis, Nginx sobrescreve forwarded headers. Aceite: duas réplicas compartilham limite; saturação e Redis indisponível têm política fail-closed para operações sensíveis; sem retry de POST não idempotente.
- [ ] **G04 — Borda segura:** CORS exato, CSP no web/Nginx, HSTS, request ID, Problem Details, redaction, tracing, proteção contra rota admin e SSRF. SSE streaming sem buffering indevido, idle timeout/heartbeat, cancelamento. Aceite: teste de upstream lento, desconexão, rotas internas e admin, sem leak de erro.
- [ ] **G05 — Resiliência e carga:** limites de pool, circuit breaker por upstream, métricas p95/p99, conexões SSE, testes de carga e falha de instância, configuração de réplicas Nginx. Aceite: critérios comuns e comportamento degradado medido, sem blocking I/O no event loop.

Configuração por ambiente: `OIDC_ISSUER_URI`, `OIDC_WEB_CLIENT_ID`, client secret só host, Redis, URLs privadas de serviços, origins, trusted proxies e limites. `./mvnw clean verify` planejado; WebTestClient, stubs HTTP, Redis/Keycloak real em integração e testes de contrato com serviços. Sem Docker.
