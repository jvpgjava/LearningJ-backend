# Plataforma educacional aberta

Especificação inicial • 11/12/2026 • Nome provisório

Plataforma gratuita para estudantes, professores, pesquisadores e autores: cursos, materiais, avaliações, certificados, trilhas, IA contextual, desafios de programação originais, blog e rede social. Web, Android e iOS. Nenhum paywall. Quotas justas de IA e execução de código são permitidas para manter o serviço sustentável.

Este pacote contém somente READMEs de projeto. Não contém código executável, AGENTS.md, arquivos de instrução de agentes, Dockerfile ou documentação duplicada. As fases são planejamento, não funcionalidades implementadas. A marca, a licença do código, os domínios DNS, o provedor de IA e o tamanho das VPS ainda não foram definidos.

## 1. Decisões de arquitetura

Cinco microsserviços de negócio, mais gateway e dois componentes auxiliares de runtime (Keycloak e worker isolado de execução de código). Cada serviço é um monólito modular internamente, com arquitetura hexagonal por domínio. Não criar um serviço por entidade. Monorepo inicialmente, builds e releases independentes. Não usar Docker, Kubernetes, Testcontainers, service mesh, Eureka ou Config Server nesta etapa. Não criar microfrontends. Não copiar código do Énóis.

| Componente | Módulos / propriedade de dados | Porta local sugerida |
|---|---|---:|
| [Identity](services/identity-service/README.md) | perfil, autorização, organizações, convites, auditoria de acesso | 8081 |
| [Education](services/education-service/README.md) | catálogo, autoria, materiais, aprendizagem, avaliações, certificados, desafios, progresso | 8082 |
| [Community](services/community-service/README.md) | social, blog, fórum, moderação, notificações, temas, gamificação | 8083 |
| [Knowledge](services/knowledge-service/README.md) | documentos indexados, jobs, chunks, embeddings e ACL projetada | 8084 |
| [AI](services/ai-service/README.md) | conversas, prompts, gerações, quotas e consumo | 8085 |
| [Gateway](services/api-gateway/README.md) | roteamento, BFF, sessão web Redis; sem dados de negócio | 8080 |
| [Web](apps/web/README.md) | Angular 22 | 4200 (dev) |
| [Mobile](apps/mobile/README.md) | Kotlin Multiplatform + Compose Multiplatform | — |
| [Worker](workers/code-runner/README.md) | execução descartável, sem acesso a bancos de negócio | — |
| [Infraestrutura](infrastructure/README.md) | Jenkins, VPS, Nginx, Kafka, PostgreSQL, Redis, Keycloak, storage | rede privada |

```mermaid
flowchart TD
  W[Angular 22] --> N[Nginx HTTPS]
  M[KMP Android e iOS] --> N
  N --> G[API Gateway / BFF]
  G --> I[Identity]
  G --> E[Education]
  G --> C[Community]
  G --> A[AI]
  G -. status de indexacao autorizado .-> K[Knowledge]
  I --> IDP[Keycloak OIDC]
  G --> IDP
  A --> K
  A --> P[API de IA parceira]
  K --> V[(PostgreSQL pgvector)]
  E --> S[Object storage privado]
  K --> S
  I <--> B[Kafka privado]
  E <--> B
  C <--> B
  K <--> B
  A <--> B
  B <--> R[Worker isolado em VPS separada]
```

Cada serviço possui banco lógico, usuário e migrations próprios. Uma instância PostgreSQL compartilhada é aceitável inicialmente; não fazer joins entre bancos, FKs entre serviços, acesso direto às tabelas alheias ou transações distribuídas. O Keycloak tem banco e credenciais próprios. Os arquivos ficam em storage privado compatível com S3 (gerenciado ou instalado sem Docker); PostgreSQL guarda metadados, nunca vídeos grandes. Redis é efêmero e não substitui persistência de negócio. Usar URLs internas estáticas configuradas por ambiente; Kafka para tarefas assíncronas e propagação de fatos, HTTP para consultas com resposta imediata. Nada de cadeias longas de chamadas síncronas.

## 2. Stack e compatibilidade

- Java 27, Spring Boot 4.2.x, Spring Cloud 2026.0.x, Spring AI 2.1.x, com BOMs e patches estáveis compatíveis fixados no build. Java 27 não é LTS: acompanhar atualizações de segurança e planejar migração para LTS posterior. Validar Maven Wrapper, JaCoCo, ArchUnit, drivers, plugins e runtime ONNX com JDK 27 antes de iniciar; não desabilitar verificações para contornar incompatibilidades. Se um plugin crítico ainda não suportar bytecode 27, registrar o bloqueio neste README e pedir decisão antes de alterar a versão.
- Spring MVC nos serviços de negócio por padrão; Spring Cloud Gateway WebFlux no gateway; não misturar bloqueio no event loop. RestClient para HTTP síncrono, streaming reativo/SSE com cancelamento e executores limitados. Virtual threads opcionais após medir; não resolvem saturação de banco ou quotas de IA.
- Spring Security OAuth2/OIDC, Keycloak, Spring Data JPA/Hibernate, Jakarta Validation, Flyway, PostgreSQL, pgvector, Apache Kafka KRaft, Redis, Resilience4j, OpenAPI, AsyncAPI, Micrometer/OpenTelemetry. JUnit, Mockito, ArchUnit, JaCoCo, WireMock ou equivalente. Não usar H2 para validar SQL PostgreSQL.
- Angular 22, TypeScript estrito, standalone, Signals, RxJS, CSS tokens, Vitest, Playwright, ESLint e Prettier. Node/TypeScript conforme matriz oficial Angular; npm ci com lockfile. SSR para páginas públicas quando necessário, nunca cache público de dados privados.
- Kotlin Multiplatform, Compose Multiplatform (Jetpack Compose no ecossistema Android), Gradle Wrapper, catálogo de versões, Ktor Client, Kotlinx Serialization/Coroutines, Material 3, SQLDelight ou Room KMP após validação. Xcode/macOS obrigatórios para build e assinatura iOS; Jenkins Linux não compila iOS sozinho.
- Jenkins, Linux LTS, systemd, Nginx, TLS, backups, Prometheus/Grafana. Sem Docker inclusive nos testes iniciais. Kafka, Redis e bancos reais instalados ou provisionados por ambiente.

## 3. Convenção hexagonal obrigatória (todos os serviços de negócio)

Pacotes por contexto, não por camada global. Namespace provisório `br.org.educacao` (substituir quando houver domínio definitivo).

```text
src/main/java/br/org/educacao/education/
  EducationApplication.java
  course/
    domain/
      model/
      valueobject/
      event/
      service/
      exception/
    application/
      port/in/
      port/out/
      usecase/
      command/
      query/
    adapters/
      in/
        web/
          v1/
            controller/
            dto/request/
            dto/response/
            mapper/
        messaging/
      out/
        persistence/
          entity/
          repository/
          mapper/
        messaging/
        http/
        storage/
    infrastructure/config/
  shared/                         # apenas componentes técnicos locais
src/main/resources/db/migration/
src/test/java/...                 # espelhar módulos e camadas
```

- Domain Java puro, sem Spring/JPA/Jackson/Kafka; invariantes no agregado, value objects e tipos explícitos. Application usa portas, não adapters. Entrada REST/mensageria chama use case; saída implementa porta. Transações na fronteira do caso de uso via configuração/decorador. Entidades JPA não são entidades do domínio nem respostas REST. Não criar interfaces vazias para cada classe nem duplicar modelos sem propósito; usar records imutáveis onde adequado.
- Comunicação entre módulos pelo contrato público do módulo ou eventos; não acessar adapters internos vizinhos. ArchUnit bloqueia dependências proibidas e ciclos. Evitar módulo shared de negócio entre serviços. Configuração Spring e wiring na infraestrutura. Injeção por construtor; sem field injection, reflection desnecessária ou estado mutável global. Nomes em inglês, documentação de produto em português, UTC em persistência, UUIDs opacos (não são mecanismo de autorização).
- Controllers e DTOs HTTP sempre dentro de `adapters/in/web/v1/`. URLs públicas `/api/v1/...`; rotas internas `/internal/v1/...` com credencial de serviço e nunca roteadas publicamente. Em mudança incompatível criar `web/v2/controller` e DTOs v2; reutilizar use cases quando possível, manter v1 com testes e plano de depreciação (Sunset e Deprecation quando aplicáveis). Mudança aditiva não exige v2. Não versionar domínio por versão HTTP. Kafka tem versão própria.
- REST: 201 + Location em criação, 202 para jobs com status consultável, 204 sem corpo, 400 validação, 401 sem identidade, 403 sem privilégio, 404 quando necessário ocultar existência, 409 conflito, 413 tamanho, 429 quota, 503 indisponibilidade, 504 timeout. RFC 9457 Problem Details com código estável e traceId, sem stack trace, SQL, e-mail ou detalhe interno. Paginação limitada por cursor para feeds e histórico; ordenação e filtros por allowlist. OpenAPI YAML/JSON como contrato, AsyncAPI e JSON Schema para eventos (não são documentos MD de IA). Proibir mass assignment; DTOs de escrita explícitos.

## 4. Identidade e fronteiras de confiança

Keycloak é o único emissor OIDC e gerencia credenciais, MFA, recuperação, sessões e login social opcional. Identity é dono de perfis, papéis e concessões de negócio. ID de usuário interno ligado ao `sub` estável do emissor; e-mail não é identificador. Web usa BFF com cookie Secure, HttpOnly, SameSite=Lax (avaliar fluxo), CSRF token, sessão Redis; tokens ficam no servidor. Mobile usa Authorization Code + PKCE S256 no navegador do sistema, sem client secret, tokens em Keychain/Keystore. Todos os serviços validam assinatura, issuer, audience, expiração e autorização de recurso; token de serviço não equivale a autorização do aluno. Definir audiences e troca/propagação de token com escopo mínimo; se token exchange não estiver configurado, usar contrato interno autenticado com identidade do ator verificável e autorização de recurso na origem, nunca confiar em header de usuário arbitrário.

RBAC + propriedade + escopo de organização/curso + estado do recurso. Usuário pode acumular papéis; STUDENT padrão; TEACHER/RESEARCHER/AUTHOR criam somente nos escopos concedidos. Role administrativa não implica acesso a pesquisa privada. Permissões sensíveis e revogações consultam fonte autoritativa (falhar fechado); projeções Kafka são auxiliares, não concedem acesso por si sós. Não confiar em guards Angular/KMP. Não permitir atribuição de roles superiores à própria delegação; operações críticas auditadas e MFA/reautenticação.

## 5. Kafka e consistência

Envelope: `eventId`, `eventType`, `schemaVersion`, `occurredAt`, `producer`, `aggregateId`, `aggregateVersion`, `correlationId`, `causationId`, `payload` mínimo. Topic `education.material.validated.v1` etc. Chave por agregado; ordenação somente por partição; não presumir ordem global. Publicar via transactional outbox (mesma transação do dado) com poller seguro e retries; entrega pelo menos uma vez. Consumidores deduplicam eventId em inbox transacional; versões impedem regressão por eventos atrasados. Backoff com jitter, número máximo de tentativas, DLT, replay administrativo autorizado e auditado. Kafka ACL por principal e topic, TLS/SASL conforme ambiente. Sem senha, token, conteúdo bruto de documento, código sensível ou dados pessoais desnecessários nos eventos.

| Topic v1 (nome completo) | Produtor → consumidores | Conteúdo mínimo |
|---|---|---|
| identity.user.registered.v1 | Identity → Community/Education | userId, status |
| identity.access.changed.v1 | Identity → todos os interessados | subjectId, scopeId, revision |
| education.course.published.v1 | Education → Community | courseId, version |
| education.material.validated.v1 | Education → Knowledge | materialId, revision, courseId, storageKey opaco, checksum |
| education.material.revoked.v1 | Education → Knowledge/AI | materialId, revision |
| knowledge.document.indexed.v1 | Knowledge → Education | materialId, revision, status |
| education.course.completed.v1 | Education → Community | userId, courseId, completionId |
| ai.generation.requested.v1 | AI → worker interno AI | jobId, generationType |
| ai.generation.completed.v1 | AI → Education (se solicitado) | jobId, targetId, draftId |
| education.submission.requested.v1 | Education → Runner | submissionId, jobRef, version |
| education.submission.evaluated.v1 | Runner → Education | submissionId, attemptId, verdict, métricas limitadas |
| community.theme.published.v1 | Community → Gateway (opcional) | themeId, revision |

Não usar Kafka para transportar arquivos grandes ou código bruto: jobRef autoriza retirada de payload por endpoint interno dedicado e TTL curto. O runner não tem credenciais de negócio. O estado do job e a autorização de acesso ao resultado pertencem ao serviço dono.

## 6. Segurança obrigatória em TODAS as fases

Base: OWASP ASVS 5 nível 2 como alvo, OWASP API Security Top 10, OWASP GenAI. Controles e testes negativos são parte da entrega, não uma etapa final opcional. Sem alegação de segurança absoluta.

| Risco | Controle obrigatório | Teste de aceitação |
|---|---|---|
| Secrets frontend/repo | API key IA só em AI; secrets injetados pelo Jenkins/host; sem credenciais em bundle, APK/IPA, logs, YAML público ou Git; secret scanning | escanear fontes e artefatos; falhar se houver segredo real; se houver vazamento, revogar e rotacionar |
| Entradas inválidas | validação server-side DTO, domínio, tamanho, formato, MIME real, enum, limites JSON e paginação | inválidos e campos extras perigosos rejeitados sem alterar estado |
| SQL injection | parâmetros preparados/JPA, filtros e ordenação allowlist; sem concatenar SQL com entradas | tentativas em busca, sort, filtros e metadados não alteram consulta |
| Prompt injection | instruções separadas de dados, documentos não confiáveis, ferramentas desativadas por padrão, autorização externa ao LLM, schemas e limites de saída | instrução maliciosa em PDF/pergunta não dá acesso a fontes privadas, ferramentas ou ações |
| XSS | sanitização HTML por allowlist no servidor; escape no contexto; Angular template seguro, CSP; sem bypassSecurityTrustHtml para conteúdo de usuário | conteúdo persistido/refletido não executa script em web/mobile |
| IDOR/BOLA/BFLA | validar ator, ação, escopo e objeto em toda leitura/escrita/download/job; default deny; sem confiar em ID do body | usuário A não lê/altera objeto de B nem usa rota admin; verificar listas e SSE |
| SSRF | não buscar URL arbitrária por padrão; allowlist HTTPS, DNS/IP/redirect validados, bloqueio de loopback/privados/link-local/metadata, egress firewall | destinos proibidos e redirecionamentos são bloqueados em ambiente de teste |
| Senhas | Keycloak com política de hash adaptativo (Argon2id se suportado, alternativa adequada), MFA, recuperação expirada e single-use, nenhum texto puro | verificar config de hash, fluxos reset e ausência de senha em logs/banco da app |
| DoS/DDoS | quotas por IP/usuário/ação, concorrência, filas e uploads limitados, timeouts, backpressure, proteção de borda; sem prometer resistir DDoS volumétrico só com app | 429/503 controlados, serviço saudável sob carga definida |
| Enumeração/admin | respostas equivalentes em login/reset; rotas admin explicitamente protegidas, sem endpoints internos públicos; Swagger/Actuator restritos | resposta não denuncia existência da conta; rota admin sem role é negada |
| Erro com vazamento | Problem Details sanitizado, logs estruturados com redaction, correlation ID | erro não retorna stack trace, query, token ou dados de terceiros |
| Time request | timeouts de conexão/leitura/total, cancelamento SSE, filas com prazo, deadline propagado; reduzir timing side-channels de login/token com comparações adequadas e trabalho equivalente | upstream lento termina no prazo; cancelamento libera recursos; comparar distribuições de tempo de login/reset |
| CSRF/CORS | cookie BFF + CSRF em ações mutáveis; origins exatas, sem wildcard com credenciais; CSP/HSTS | origem não autorizada e POST sem token CSRF falham |
| Upload e supply chain | quarentena, scanner, extensão+magic bytes, limite de descompressão, parser isolado, dependências fixadas, SCA/SBOM | arquivo inválido/quarentena não é servido/indexado; build bloqueia vulnerabilidade crítica sem exceção formal |
| Privacidade | consentimentos quando aplicáveis, base legal definida, retenção, exportação/exclusão, minimização, acesso a pesquisa privada | exclusão/revogação interrompe recuperação RAG, downloads e cache; registro de auditoria sem conteúdo sensível |

Logs e tracing não coletam prompts, documentos, tokens ou senhas por padrão. Não armazenar segredos em environment.ts, BuildConfig, Info.plist ou recursos públicos. CORS não é autenticação. Testes ofensivos somente em ambiente próprio/autorizado. DAST/ZAP em homologação. Definir tratamento de incidentes, comunicação de vulnerabilidades e rotação. LGPD requer validação jurídica de políticas, principalmente pesquisa e menores; não presumir conformidade automática.

## 7. Qualidade, cobertura e critérios de entrega

Metas iniciais, ajustáveis por decisão explícita: backend por serviço JaCoCo 85% linhas, 80% branches; domínio/application 90% linhas e 85% branches. Web Vitest 85% linhas/statements/functions, 80% branches. Mobile commonMain lógica 80% linhas e branches quando ferramenta suportar; não confundir cobertura JVM com iOS, executar testes nos dois alvos. Cobrir todos os casos críticos de autorização, idempotência, recuperação de senha, publicação, nota, progresso, indexação, revogação e execução isolada; percentual não substitui cenários. Não excluir regras de negócio para bater meta; exclusões de código gerado justificadas. Gates de lint, compilação, arquitetura, unitários, integração, contrato, cobertura e segurança no Jenkins. Maven `./mvnw clean verify`, sem `-DskipTests`; Vitest com coverage e Playwright; Gradle tests por alvo e build Android/iOS. Não prometer cobertura antes de medir.

Integração com PostgreSQL/pgvector, Kafka e Redis reais em ambiente local/CI dedicado, com banco/schema/topic namespace por build, migrations e limpeza determinística. Não exigir Docker/Testcontainers. Mocks apenas nos unitários/contratos de terceiros; WireMock para falha e resposta da API parceira, smoke real opcional com chave protegida. Testar concorrência, rollback, duplicidade de eventos, revogação, timeout e falhas parciais. Testar acessibilidade WCAG 2.2 AA como meta e jornadas E2E.

## 8. Roadmap global — ordem recomendada

| Fase | Entrega vertical e ordem | Critério de saída |
|---|---|---|
| F00 | Infra I01–I03 + fundação dos cinco serviços/Gateway; Web W01; Mobile M01 | builds mínimos, dependências compatíveis, serviços reais locais, pipelines iniciais |
| F01 | Identity ID02–ID05 → Gateway G02–G04 → Web W02 + Mobile M02 | cadastro/login/roles, sessão segura, revogação e testes BOLA |
| F02 | Education E02–E05 → Web W03–W04 + Mobile M03 | criador autorizado publica curso com material limpo; aluno estuda e retoma |
| F03 | Education E06–E08 → Web W05 + Mobile M04 | avaliação, trilha, certificado gratuito e verificação |
| F04 | Knowledge K02–K05 → AI A02–A04 → Web W06 + Mobile M05 | upload indexado ONNX, tutor com fonte e isolamento de documentos |
| F05 | AI A05–A06 + Education E09 → Runner R01–R04 (isolamento obrigatório) → Web W07 + Mobile M06 | desafio original validado; submissão segura habilitada só após gate |
| F06 | Community C02–C05 → Web W08 + Mobile M07 | feed/blog/fórum com denúncia e moderação |
| F07 | Community C06–C08 → Web W09 + Mobile M08 | temas, notificações e gamificação integrados |
| F08 | hardening de cada componente + Infra I04–I08 → Web W10 + Mobile M09 | restore testado, carga medida, segurança validada e release |

As fases internas F00 dos serviços são identificadas pelo código 01 de cada README; implementar somente o necessário para os contratos previstos. Infra I04/I05 (TLS, deploy e observabilidade) deve ser antecipada antes de qualquer ambiente público. Mobile pode avançar em paralelo após contratos. MVP público recomendado ao final de F04, somente depois dos gates de produção F08 aplicáveis; social e execução de código podem ser lançados depois. Não criar endpoint fake para liberar funcionalidade indisponível.

## 9. Como usar as fases com uma ferramenta de desenvolvimento

Cada README contém tarefas com identificadores e aceite. Use uma fase por vez, em um commit/PR pequeno. A documentação vive nos READMEs, sem criar arquivos MD específicos para IA. Manter marcação de status e comandos reais no README correspondente. Exemplo de solicitação externa ao repositório:

> Implemente apenas a fase E02 de services/education-service/README.md. Leia o README raiz e o README do componente; preserve os contratos e as decisões existentes. Entregue implementação, migrations, testes positivos/negativos, cobertura, OpenAPI e resultados de build. Não implemente fases futuras, não use Docker e não crie novos arquivos Markdown além dos READMEs. Se houver incompatibilidade de versões, bloqueio ou teste não executado, informe exatamente. Atualize somente o status comprovado e os comandos de execução no README.

## 10. Referências e limites

- [Énóis backend](https://github.com/Rede-ENois/enois-backend) e [arquitetura](https://github.com/Rede-ENois/enois-backend/blob/main/docs/ARCHITECTURE.md): inspiração na organização por domínio/hexagonal. GPL-3.0; nenhum código reproduzido.
- [Énóis gateway](https://github.com/Rede-ENois/Api-gateway): gateway Go para Cloud/ML, referência de controle de admissão, concorrência e timeout; não adotado como implementação.
- [Spring Boot requisitos](https://docs.spring.io/spring-boot/system-requirements.html), [Spring Cloud 2026.0](https://spring.io/blog/2026/11/20/spring-cloud-2026-0-0-has-been-released/), [Spring AI 2.1 GA](https://spring.io/blog/2026/11/20/spring-ai-2-1-0-GA-available-now/).
- [Spring AI ONNX](https://docs.spring.io/spring-ai/reference/api/embeddings/onnx.html), [pgvector](https://docs.spring.io/spring-ai/reference/api/vectordbs/pgvector.html), [Angular testing](https://angular.dev/guide/testing), [Angular versões](https://angular.dev/reference/versions), [Compose Multiplatform](https://kotlinlang.org/docs/multiplatform/compose-multiplatform.html), [compatibilidade KMP](https://kotlinlang.org/docs/multiplatform/compose-compatibility-and-versioning.html).
- [OWASP ASVS](https://owasp.org/projects/asvs/), [API Security](https://owasp.org/projects/api-security-project/), [GenAI Prompt Injection](https://genai.owasp.org/llm2026/llm012026-prompt-injection/), [Jenkins](https://www.jenkins.io/doc/).

Consulta documental em 11/12/2026, não auditoria integral dos repositórios nem benchmark. A implementação deverá validar patches efetivos, licença dos modelos/dados, fornecedor de IA, limites de VPS e processos jurídicos. Nenhum teste de código foi executado neste planejamento.

## 11. Status da implementação — F00 (fundação do backend)

Implementado em 2026-12-11 (branch `main`, repositório `jvpgjava/LearningJ-backend`).

### Build e testes

- `./mvnw clean verify` — BUILD SUCCESS (3 min 11 s), Java 27 (Eclipse Temurin 27.0.1.1+4), Spring Boot 4.2.0, Spring Cloud 2026.0.0, Spring AI 2.1.0.
- 73 testes de unidade/smoke/arquitetura, 0 falhas: identity 15, education 15, community 13, knowledge 13, ai 13, gateway 4.
- Cobertura JaCoCo (limites: linhas ≥ 0,80, branches ≥ 0,70): identity 0,93/0,88; education 0,94/0,93; community 0,94/0,90; knowledge 0,94/0,90; ai 0,93/0,90. Gateway sem verificação de cobertura (só há a classe `Application`).
- Escopo: fundação de cada serviço (ID01, E01, C01, K01, A01, G01) — módulo Maven próprio, hexagonal por domínio, SecurityConfig resource server JWT com fail-fast sem `OIDC_ISSUER_URI`, Problem Details RFC 9457, Flyway com outbox/inbox, ArchUnit, 41 rotas estáticas no gateway. Sem endpoints de negócio.

### Validação JDK 27 (comprovada pelo build)

- JaCoCo 0.8.16 e ArchUnit 1.5.1 suportam Java 27 (bytecode 71); Maven Wrapper 3.9.10 e Spring Boot 4.2.0 validados com JDK 27.
- Diferenças reais encontradas contra a documentação do Boot 3: starter do gateway é `spring-cloud-starter-gateway-server-webflux`; ONNX no Spring AI 2.1 é `spring-ai-starter-model-transformers` (não existe `spring-ai-starter-model-onnx`); núcleo de modelo é `spring-ai-model` (não existe `spring-ai-core`); testes divididos em `spring-boot-webmvc-test`, `spring-boot-webtestclient` (bean `WebTestClient` exige `@AutoConfigureWebTestClient`) e `spring-boot-security-test`; não existem `@MockBean`/`@MockitoBean`; auto-configs mudaram de pacote (`org.springframework.boot.jdbc.autoconfigure.*`, `org.springframework.boot.hibernate.autoconfigure.*`); no Gateway 5.1 as rotas usam o prefixo `spring.cloud.gateway.server.webflux`.

### Pendente — não executado nesta VM (não é defeito do código)

- Testes de integração com banco real (`OutboxMigrationIT`, 1 por serviço, e `RouteProxyIT` do gateway) são habilitados com `-Dlearningj.it.enabled=true`, mas não rodam nesta VM: o sandbox intercepta conexões TCP feitas por processos Java, inclusive para o PostgreSQL local (`PSQLException: Protocol error. Session setup failed.` com `sslmode=disable`). Em máquina normal ou CI, executar com o banco local e usuário por serviço (`IDENTITY_DB_USERNAME`, `EDUCATION_DB_USERNAME`, `COMMUNITY_DB_USERNAME`, `KNOWLEDGE_DB_USERNAME`, `AI_DB_USERNAME`).
- Round-trip pgvector e smoke de inferência ONNX (K01) não foram executados: a extensão pgvector não estava disponível nesta VM (é criada por provisionamento, fora das migrations) e o modelo ONNX é baixado do GitHub na primeira inicialização do knowledge-service. A seleção do modelo é decisão de K03.
- Keycloak não estava instalado nesta VM; a inicialização completa de um serviço com emissor OIDC real ainda não foi exercida.
