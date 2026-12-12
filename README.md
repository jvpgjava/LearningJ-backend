<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/learningj-logo-dark.svg" />
    <source media="(prefers-color-scheme: light)" srcset="docs/learningj-logo.svg" />
    <img alt="LearningJ — Plataforma educacional aberta" src="docs/learningj-logo.svg" width="420" />
  </picture>
</p>

<p align="center"><strong>Aprendizado aberto, trilhas guiadas e certificados verificáveis — sem paywall para quem quer aprender e ensinar.</strong></p>

<p align="center">
  <a href="https://github.com/jvpgjava/LearningJ-frontend"><img alt="Frontend web" src="https://img.shields.io/badge/Frontend-Angular-0A1F3D?style=flat-square&logo=github&logoColor=white" /></a>
  <a href="https://github.com/jvpgjava/LerningJ-app"><img alt="App mobile" src="https://img.shields.io/badge/Mobile-Kotlin_Multiplatform-FF6B00?style=flat-square&logo=github&logoColor=white" /></a>
</p>

<p align="center">
  <img alt="Java 27" src="https://img.shields.io/badge/Java-27-0A1F3D?style=flat-square&logo=openjdk&logoColor=white" />
  <img alt="Spring Boot 4.2" src="https://img.shields.io/badge/Spring_Boot-4.2-0A1F3D?style=flat-square&logo=springboot&logoColor=white" />
  <img alt="PostgreSQL + pgvector" src="https://img.shields.io/badge/PostgreSQL-pgvector-0A1F3D?style=flat-square&logo=postgresql&logoColor=white" />
  <img alt="Keycloak" src="https://img.shields.io/badge/Keycloak-OIDC-FF6B00?style=flat-square&logo=keycloak&logoColor=white" />
  <img alt="Redis" src="https://img.shields.io/badge/Redis-sess%C3%A3o_e_limites-FF6B00?style=flat-square&logo=redis&logoColor=white" />
  <img alt="Kafka" src="https://img.shields.io/badge/Kafka-eventos-0A1F3D?style=flat-square&logo=apachekafka&logoColor=white" />
</p>

> **Este repositório é o backend do LearningJ**: cinco microsserviços de negócio, um API Gateway/BFF e um worker isolado de execução de código (roadmap). A experiência de quem estuda e ensina vive no [frontend web](https://github.com/jvpgjava/LearningJ-frontend) e no [app mobile](https://github.com/jvpgjava/LerningJ-app); aqui ficam identidade, catálogo, aprendizagem, avaliações, trilhas e certificados — as regras que sustentam a plataforma.

## Sobre o Projeto

Conhecimento de qualidade está espalhado: um curso bom atrás de assinatura aqui, um material solto sem contexto ali, uma trilha que ninguém acompanha até o fim. Quem ensina, por sua vez, raramente tem uma casa aberta para publicar, organizar e ver o progresso de quem aprende — sem transformar cada aula em produto.

O **LearningJ** nasce para juntar essas pontas: uma plataforma educacional aberta para estudantes, professores, pesquisadores e autores, em que aprender e publicar não dependem de paywall. Quotas justas de IA e de execução de código são permitidas para manter o serviço sustentável, mas o conteúdo e o percurso de aprendizagem são gratuitos.

Este backend é a base dessa promessa. Ele cuida de quem você é (identidade, papéis e organizações), do que existe para aprender (catálogo, autoria e materiais), de como você avança (matrícula, progresso, anotações e favoritos) e de como esse avanço é reconhecido (avaliações corrigidas no servidor, trilhas com projetos e certificados verificáveis publicamente).

### Como o LearningJ ajuda no dia a dia

- **Estudar sem barreira de entrada** — catálogo público de cursos publicados, matrícula gratuita e progresso por aula, módulo e curso, com retomada da última posição, anotações e favoritos.
- **Ensinar com estrutura** — Creator Studio para montar cursos com módulos e aulas ordenáveis, autosave com versão otimista, coautores, revisão e publicação agendada.
- **Materiais sob controle** — upload por URL assinada com confirmação de checksum, quarentena antes de qualquer acesso e download somente para quem tem permissão.
- **Avaliar com justiça** — questões versionadas, prazo e nota calculados no servidor, gabarito fora do alcance do aluno e feedback conforme a política do quiz.
- **Concluir e comprovar** — trilhas com pré-requisitos e projetos de portfólio, e certificados em PDF com QR Code e verificação pública, sem expor e-mail ou dados desnecessários.
- **Crescer com a comunidade** *(roadmap)* — conhecimento indexado com tutor de IA que cita fontes (F04), desafios de programação em worker isolado (F05) e rede social com blog e fórum (F06–F07).

## Arquitetura e Detalhes Técnicos

Cinco microsserviços de negócio, mais gateway e dois componentes auxiliares de runtime (Keycloak e o worker isolado). Cada serviço é um monólito modular internamente, com arquitetura hexagonal por domínio — sem um serviço por entidade e sem microfrontends. Sem Docker, Kubernetes, Testcontainers, service mesh, Eureka ou Config Server nesta etapa: processos Linux/systemd, Nginx, Jenkins e dependências instaladas nativamente ou gerenciadas.

| Módulo | Porta | Stack | Responsabilidade | Estado |
|---|---:|---|---|---|
| [api-gateway](services/api-gateway/README.md) | 8080 | Spring Cloud Gateway WebFlux, Redis | Roteamento, BFF com sessão segura, CSRF, limites e borda; sem dados de negócio | F01–F03 ✅ |
| [identity-service](services/identity-service/README.md) | 8081 | Spring MVC, PostgreSQL, Flyway, Keycloak OIDC | Perfil, RBAC granular, organizações, convites, auditoria de acesso | F01 ✅ |
| [education-service](services/education-service/README.md) | 8082 | Spring MVC, PostgreSQL, Kafka | Catálogo, autoria, materiais, matrícula/progresso, avaliações, trilhas, certificados | F02–F03 ✅ |
| [community-service](services/community-service/README.md) | 8083 | Spring MVC, PostgreSQL, Kafka | Social, blog, fórum, moderação, notificações, temas, gamificação | Fundação (F00) |
| [knowledge-service](services/knowledge-service/README.md) | 8084 | Spring AI, ONNX, PostgreSQL + pgvector | Documentos indexados, chunks, embeddings e ACL projetada | Fundação (F00) |
| [ai-service](services/ai-service/README.md) | 8085 | Spring AI, PostgreSQL, Redis, Kafka | Conversas, prompts, gerações, quotas e consumo | Fundação (F00) |
| [workers/code-runner](workers/code-runner/README.md) | — | Worker isolado em host separado | Execução descartável de código, sem acesso a bancos de negócio | Roadmap (F05) |
| [infrastructure](infrastructure/README.md) | rede privada | Jenkins, VPS, Nginx, systemd | Operação, deploy, Kafka, PostgreSQL, Redis, Keycloak, storage | Fundação (F00) |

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

### Decisões de engenharia

- **Hexagonal por contexto** — pacotes por domínio (`domain`, `application`, `adapters/in/web/v1`, `adapters/out`), domínio Java puro sem Spring/JPA, portas em vez de adapters e ArchUnit bloqueando dependências proibidas e ciclos. Controllers e DTOs HTTP vivem em `adapters/in/web/v1/`; URLs públicas `/api/v1/...`, internas `/internal/v1/...` nunca roteadas publicamente.
- **Banco por serviço** — cada serviço tem banco lógico, usuário e migrations Flyway próprios. Nada de joins entre bancos, FKs entre serviços ou transações distribuídas; uma instância PostgreSQL compartilhada é aceitável no início. Arquivos ficam em storage privado compatível com S3; o PostgreSQL guarda metadados, nunca vídeos grandes.
- **BFF e sessão segura** — a web usa o gateway como BFF: cookie `Secure`, `HttpOnly`, `SameSite=Lax`, token CSRF e sessão no Redis; access/refresh token nunca chegam ao JavaScript. O mobile usa Authorization Code + PKCE S256 no navegador do sistema, sem client secret. Logout revoga o token no identity-service antes de invalidar a sessão local.
- **RBAC granular com decisão autoritativa** — papéis acumuláveis, concessões (grants) com escopo, validade e revogação, e `POST /internal/v1/access/check` que nega por padrão. Ninguém atribui papel acima da própria delegação nem aprova o próprio pedido de criador; permissões sensíveis consultam a fonte autoritativa e falham fechado.
- **Outbox transacional** — fatos de negócio são gravados na mesma transação do dado (outbox/inbox por serviço) para publicação em Kafka com entrega pelo menos uma vez e deduplicação por `eventId`. *Pendência honesta:* o publisher que drena a outbox para o Kafka ainda não está ligado; hoje os eventos são registrados transacionalmente e o consumo entre serviços chega nas próximas fases.
- **Materiais em quarentena** — upload direto ao storage por URL assinada, confirmação de checksum/tamanho e estado `QUARANTINED` até o veredicto de scan; arquivo em quarentena nunca é servido nem indexado. *Pendência:* o storage real (`EDUCATION_STORAGE_BASE_URL`) e o scanner ainda precisam ser ligados e validados em ambiente real.
- **Avaliações corrigidas no servidor** — questão versionada (editar cria nova versão; o quiz fixa a versão), tentativa com prazo e nota calculados no servidor, reenvio idempotente e gabarito presente apenas no DTO do criador.
- **Certificados verificáveis** — emissão única na conclusão (exigindo aprovação nos quizzes do curso, quando houver), PDF real gerado no servidor com QR Code, revogação e verificação pública mínima por código, sem e-mail. *Limitação conhecida:* o PDF ainda identifica o aluno pelo ID interno; o nome de exibição vive no identity-service.
- **Erros sem vazamento** — Problem Details (RFC 9457) com código estável e `traceId`, sem stack trace, SQL ou detalhe interno; paginação limitada, filtros por allowlist e DTOs de escrita explícitos (sem mass assignment).

Segurança é critério de entrega em todas as fases, não etapa final: alvo OWASP ASVS 5 nível 2 e OWASP API Security Top 10, com testes negativos de autorização (BOLA/IDOR), CSRF/CORS exatos, limites de admissão no gateway (429 com `Retry-After`, corpo limitado, timeouts por rota) e segredos fora do Git, injetados pelo host/Jenkins.

## Perfis de Acesso

Papéis reais do seed do identity-service (migração `V2__identity_f01.sql`): 12 papéis e um catálogo fechado de 16 permissões. Um usuário pode acumular papéis; concessões podem ser globais ou escopadas (organização/curso), com validade e revogação.

| Papel | Quem é | Responsabilidades |
|---|---|---|
| `STUDENT` | Estudante (padrão) | Aprender: matrícula, progresso, avaliações, certificados |
| `AUTHOR` | Autor | Criar e editar cursos e enviar materiais nos escopos concedidos |
| `TEACHER` | Professor | Criar/editar cursos, materiais e gerenciar avaliações |
| `RESEARCHER` | Pesquisador | Publicar pesquisas, criar cursos e enviar materiais |
| `MENTOR` | Mentor | Editar cursos e gerenciar avaliações no escopo concedido |
| `REVIEWER` | Revisor de criadores | Revisar pedidos de professor/pesquisador/autor (`creator:review`) |
| `MODERATOR` | Moderador | Moderar conteúdo (`content:moderate`) |
| `CONTENT_MANAGER` | Gestor de conteúdo | Publicar cursos, materiais, avaliações e moderar |
| `THEME_MANAGER` | Gestor de temas | Publicar e gerenciar temas da plataforma |
| `ORGANIZATION_ADMIN` | Admin de organização | Gerenciar a organização, convites e cursos no seu escopo |
| `ADMIN` | Administrador | Catálogo completo de permissões, sem acesso automático a pesquisa privada |
| `SUPER_ADMIN` | Super administrador | Catálogo completo e maior rank de delegação |

Papel administrativo não implica acesso a conteúdo privado de terceiros: propriedade, escopo e estado do recurso continuam valendo em toda leitura e escrita.

## Roadmap e status

| Fase | Entrega | Estado |
|---|---|---|
| F00 | Fundação dos cinco serviços + gateway, infraestrutura e builds | ✅ Concluída no GitHub |
| F01 | Identity (login, perfil, RBAC, revogação) → Gateway BFF → login web/mobile | ✅ Backend e web concluídos; mobile M02 pendente |
| F01.1 | Correção dos contratos backend ↔ frontend (CSRF, sessão, permissões, payloads) | ✅ Concluída no GitHub |
| F02 | Education: catálogo/autoria, materiais, matrícula/progresso, Creator Studio | ✅ Concluída no GitHub |
| F03 | Education: avaliações, trilhas/projetos, certificados PDF + QR | ✅ Concluída no GitHub |
| F04 | Knowledge (indexação ONNX/pgvector) → AI (tutor com fontes) | ✅ Backend concluído; web W06/mobile M05 a seguir |
| F05 | Desafios de programação + code-runner isolado (gate de segurança obrigatório) | Planejada |
| F06 | Community: feed, blog, fórum, denúncias e moderação | Planejada |
| F07 | Community: temas, notificações e gamificação | Planejada |
| F08 | Hardening, operação e release (restore testado, carga, segurança validada) | Planejada |

**Validação viva pendente:** os testes offline passam (identity 201, education 297, knowledge 70, ai 58, gateway 32 na F04), mas o fluxo de ponta a ponta com Keycloak, Redis, PostgreSQL/pgvector, storage, scanner, modelo ONNX e provedor de IA reais ainda não foi exercido — ele depende de ambiente com esses serviços instalados. Na F04 o backend entrega ingestão/retrieval seguros e tutor com citações; sem provedor configurado o tutor responde no fallback extrativo offline rotulado, e PDF/DOCX/PPTX ainda são rejeitados como formato não suportado. Os testes de integração (`OutboxMigrationIT`, `RouteProxyIT`, `ProxyAuthIT`) são habilitados com `-Dlearningj.it.enabled=true` e aguardam essa validação. No ecossistema, o login mobile (M02) também segue pendente; o MVP público é recomendado ao final da F04, somente depois dos gates de produção aplicáveis da F08.

Detalhes, contratos e checklists de cada fase vivem no README de cada módulo — este documento não duplica o que já está lá.

---

## Início Rápido (Desenvolvimento Local)

### Pré-requisitos

- **JDK 27** (validado com Eclipse Temurin 27; Java 27 não é LTS — acompanhe atualizações de segurança).
- **PostgreSQL** local, com um banco e usuário por serviço (ex.: `learningj_identity`, `learningj_education`); a extensão **pgvector** é criada por provisionamento, fora das migrations.
- **Redis** local para a sessão do BFF e os limites do gateway.
- **Keycloak** com o realm `learningj` (importe `identity-service/src/main/resources/keycloak/realm-learningj.json` e troque os segredos placeholder `CHANGE-ME-BEFORE-IMPORT` antes de usar).
- **Kafka** (KRaft) para os eventos entre serviços nas fases que já os consomem.
- Sem Docker: dependências instaladas nativamente ou gerenciadas, também nos testes.

### Build e testes (offline)

```bash
./mvnw clean verify
```

Roda a suíte de unidade, smoke e arquitetura de todos os módulos sem precisar dos serviços reais. Para um módulo só:

```bash
./mvnw -pl identity-service -am verify
./mvnw -pl education-service -am verify
./mvnw -pl api-gateway -am verify
```

### Subir os serviços da F01–F03

Com PostgreSQL, Redis e Keycloak no ar, em terminais separados:

```bash
export OIDC_ISSUER_URI=http://localhost:18080/realms/learningj

./mvnw -pl identity-service spring-boot:run    # porta 8081
./mvnw -pl education-service spring-boot:run   # porta 8082
./mvnw -pl api-gateway spring-boot:run         # porta 8080 (BFF)
```

Variáveis por ambiente (valores reais fora do Git): `IDENTITY_DB_URL`/`IDENTITY_DB_USERNAME`, `EDUCATION_DB_URL`/`EDUCATION_DB_USERNAME`, `OIDC_ISSUER_URI`, `REDIS_HOST`/`REDIS_PORT`, `KAFKA_BOOTSTRAP_SERVERS` e `EDUCATION_STORAGE_BASE_URL`. Sem `OIDC_ISSUER_URI`, os serviços falham rápido na inicialização — é proposital. Os demais módulos (community 8083, knowledge 8084, ai 8085) sobem da mesma forma, mas hoje são apenas fundação.

### Testes de integração com serviços reais

```bash
./mvnw clean verify -Dlearningj.it.enabled=true
```

Exige PostgreSQL (e, conforme o módulo, Redis/Keycloak) reais e acessíveis; sem eles, esses testes não executam.
