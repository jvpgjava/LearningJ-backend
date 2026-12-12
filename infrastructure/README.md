<p align="center"><strong>LearningJ · Infraestrutura</strong></p>
<p align="center"><em>VPS, Jenkins e operação sem Docker — a casa onde o LearningJ roda.</em></p>
<p align="center"><a href="../README.md">← Voltar ao README principal</a></p>

---

[Arquitetura e critérios comuns](../README.md). Deploy inicial por processos Linux/systemd, Nginx, artefatos JAR e build Angular. Kafka KRaft, PostgreSQL/pgvector, Redis, Keycloak e storage S3 compatível, instalados nativamente ou gerenciados. Sem Docker, Kubernetes, Testcontainers ou GitHub Actions como requisito. Jenkins é CI/CD. Configuração real e scripts serão criados nas fases; este documento não é um deploy pronto.

## Topologia inicial e crescimento

| Componente | Local sugerido | Observação |
|---|---|---|
| Nginx + Gateway + web | VPS aplicação | só HTTPS público; HTTP redireciona; SSH restrito |
| Identity + Education + Community | VPS aplicação, separar sob carga | processos com usuários systemd distintos |
| Knowledge + AI | VPS dedicada quando possível | ONNX usa RAM nativa/CPU; API generativa I/O e quotas |
| PostgreSQL + Redis + Kafka | VPS privada ou serviços gerenciados | recursos e discos monitorados; separar sob pressão |
| Keycloak | VPS privada com endpoint OIDC público via proxy | administração privada, DB separado |
| Jenkins | agente/host CI separado | credenciais e builds isolados; não executar código de aluno |
| Code Runner | host dedicado separado | sandbox VM validada, sem acesso a rede de negócio |
| iOS CI | agente macOS com Xcode | Linux não compila/assina iOS |

Pode começar com uma VPS para app e dependências se orçamento exigir, desde que limites e isolamento estejam definidos, **exceto runner público**, que não roda nessa VPS. Um broker Kafka único e um PostgreSQL único não são HA; perda do host pode parar o sistema. Não prometer disponibilidade ou número de usuários sem testes. Usar rede privada/VPN e firewall; não publicar portas 5432, 6379, 9092, Actuator ou endpoints internos na internet. TLS entre hosts e credenciais por serviço; Kafka SASL/SSL e ACL, Redis ACL/TLS onde aplicável. Storage privado com política por prefixo, URLs assinadas e backups.

## Configuração e deploy

- Linux LTS atualizado, JDK 27 para aplicações, JVM suportada pelo Jenkins e Keycloak (não presumir que aceitam a mesma), Maven/Gradle Wrapper, Node conforme Angular 22. Fixar patches estáveis, checksum de binários, inventário de versões. Usuários de sistema sem shell e com menor privilégio. Nenhum comando executado como root no build; deploy por SSH com chave restrita e sudo somente para unit específica quando necessário.
- Ambientes local/test/staging/prod isolados por banco/usuário/topic/realm/storage. Sem H2 como substituto de integração. Configs de exemplo sem secret; segredos em Jenkins Credentials e/ou arquivo do host com permissões restritas (systemd LoadCredential quando viável), não em argumentos visíveis/logs/Git. Desabilitar shell tracing com segredos. Rotação de chave de IA e DB, TLS, backups e incidentes. Não confiar em mascaramento Jenkins como proteção absoluta.
- Estrutura de releases `/opt/educacao/<service>/releases/<commit>/`, symlink `current`, configs fora do diretório de release, logs journald. Units systemd com `User`, `NoNewPrivileges`, limites de memória/CPU, proteção de filesystem e reinício com backoff, validados para JVM e ONNX. Serviços vinculados a interface privada/loopback. `systemctl` para status e rollback controlado. Artefatos imutáveis com checksum; promoção do mesmo build staging → produção.
- Nginx: TLS automatizado, HSTS após validar domínio, proxy seguro, forwarded headers sobrescritos, limites de body/conexão e timeouts, cache apenas estático/publicável, SSE sem buffering indevido. Servir Angular estático por versão; se SSR habilitado, processo Node separado e cache somente público. CORS same-origin web por padrão. OIDC issuer público e admin em rede privada. Certificados e DNS monitorados.
- Flyway: migrations por serviço, role de migration distinta da role runtime, expand/contract compatível com v1/v2 e releases antigas, backup antes de alteração destrutiva. Não usar ddl-auto update em produção. Não reverter schema cegamente durante rollback; testar compatibilidade e procedimento de restauração. Inicialmente banco real por serviço na mesma instância, PgBouncer somente após teste com transações/prepared statements/driver.

## Jenkins — pipeline esperado

1. Checkout do commit e verificação de branches/PRs; contribuições não confiáveis não recebem secrets de produção.
2. Resolver dependências com wrappers/lockfiles; lint, format check e SAST/secret scanning (ex. Gitleaks), SCA e SBOM (CycloneDX ou equivalente), gates de vulnerabilidade e exceção formal com prazo.
3. Build e testes unitários/ArchUnit; provisionar banco PostgreSQL/pgvector e Kafka/Redis/Keycloak reais de CI, isolados por build, migrations; integração/contratos, JaCoCo, Vitest coverage, Android e iOS no agente apropriado. Arquivar JUnit, cobertura e relatórios mesmo em falha. Limpar ambiente de teste. Não usar Testcontainers.
4. Empacotar JAR, arquivos Angular e app conforme alvo; checksum/SBOM; publicar artefatos versionados em repositório seguro. Nenhum secret nos artefatos. Aplicar gates obrigatórios e não pular testes para deploy.
5. Deploy staging via SSH restrito, migration compatível, trocar symlink e restart/rolling, readiness/smoke de API e Playwright; DAST autenticado em ambiente autorizado, teste de contrato v1.
6. Aprovação explícita para produção, lock por ambiente, backup conforme risco, promover artefato testado, drenar/reiniciar réplicas, smoke; rollback para release anterior quando compatível, ou plano de recuperação de dados quando não.
7. Registro de commit, versão, migrations, ambiente, aprovador e resultado. Notificar falhas sem secrets. Mobile: AAB/IPA assinados por agente autorizado, promoção para testes internos; publicação em lojas não automática por padrão.

## Observabilidade, carga e disponibilidade

Métricas RED (rate, errors, duration), JVM heap e memória nativa ONNX, HikariCP, queries lentas, disk/WAL, Kafka lag/DLT/idade de job, Redis memória/evictions, storage egress, SSE conexões, quotas/tokens IA, fila do runner. OpenTelemetry com correlationId/eventId; Prometheus/Grafana privados. Logs estruturados e redaction, retenção por classe de dados. Health liveness não consulta cada dependência; readiness verifica recursos essenciais e evita restart em cascata. Alertar saturação, 5xx, backup falho e certificado próximo de expirar. Limites por serviço e conexão de banco somados entre réplicas; autoscaling manual/automatizado inicialmente com systemd/Nginx e novas VPS, sem K8s. Não usar cache para ignorar revogação de acesso.

Metas provisórias a validar com k6: 100, 500, 1.000 e 5.000 usuários ativos simulados; registrar taxa de requisição, proporção leitura/escrita, streams IA simultâneos e uploads. Exemplo: 1.000 usuários com 12 req/min = 200 req/s externas em média, não capacidade comprovada. Começar com p95 API comum <= 500 ms e erro <1% no cenário acordado (excluir 4xx esperados; IA/upload medidos separadamente), primeira resposta IA e tempo de job medidos por percentis. Ramp-up, pico, soak e recuperação. Determinar capacidade pelo ponto de saturação e headroom; só então dimensionar VPS. CDN para vídeos/mídia autorizados, cache de catálogo público, FTS antes de OpenSearch, índices e cursores, réplicas read-only quando necessário. DDoS volumétrico requer proteção do provedor/CDN; rate limiting de aplicação sozinho não basta.

Backups criptografados fora do host, PostgreSQL base backup/WAL conforme viabilidade, storage versionado, configurações e realm Keycloak protegidos, chaves separadas. RPO inicial sugerido 24 h e RTO 4 h para MVP, não garantidos; testar restore em staging e ajustar conforme necessidade. Kafka não é backup do banco. Teste de desastre, rotação e recuperação de chaves; exclusões LGPD respeitam retenção e restauração não reativa dados revogados.

## Fases

- [ ] **I01 — Inventário e baseline:** escolher VPS/região/SO, DNS provisório, rede privada, JDKs, toolchains, usuários, firewall, orçamento e dependências. Aceite: versões comprovadas, portas internas não públicas, sem Docker; limites de hardware registrados.
- [ ] **I02 — Dependências locais/CI:** instalar PostgreSQL, pgvector, Kafka KRaft, Redis, Keycloak, storage e scanner; DB/users por serviço, ACL e backups iniciais; scripts idempotentes e comandos documentados. Aceite: testes reais com namespaces de CI e limpeza; sem secret no repo.
- [ ] **I03 — Jenkins inicial:** pipeline por componente, wrappers, build/teste/coverage, lint/SCA/SBOM/secret scan, artefatos imutáveis, agente macOS planejado. Aceite: pipeline falha com teste/coverage/secret; nenhuma credencial prod em PR não confiável.
- [ ] **I04 — Staging/deploy/TLS:** Nginx, systemd, releases e rollback, OIDC público, private endpoints, smoke e e2e; configurar pipeline de promoção. Aceite: deploy e rollback ensaiados, TLS válido, rotas administrativas/actuator privadas.
- [ ] **I05 — Observabilidade:** OTel, metrics, logs, alertas e dashboards; SSE, ONNX, filas, DB e storage; health e redaction. Aceite: simular falha e detectar alerta sem expor conteúdo privado.
- [ ] **I06 — Backups e recuperação:** backup externo, restore banco/storage/Keycloak, retenção, incidentes e rotação; medir RPO/RTO. Aceite: restauração completa testada, credenciais rotacionáveis e plano registrado neste README.
- [ ] **I07 — Segurança e capacidade:** DAST autorizado, revisão ASVS/API/GenAI, testes de carga/soak/k6, saturação e dimensionamento, regras de proxy, WAF/CDN se necessário. Aceite: relatórios com limitações, metas demonstradas ou bloqueio de release; runner só em host isolado aprovado.
- [ ] **I08 — Produção e evolução:** aprovação, deploy, health e smoke, monitoramento, patching, escalabilidade por réplicas, estratégia de HA de PostgreSQL/Kafka após demanda; revisar custos IA/storage/tráfego. Aceite: evidência de rollback, backups, incidentes, segurança e capacidade; sem alegação de HA em nó único.

## Decisões ainda pendentes

Proveedor/API de IA e políticas de retenção; hardware, virtualização e orçamento VPS; serviço de storage e e-mail; domínio/marca; credenciais Apple/Google e agente macOS; requisitos legais e política de licença; limites reais de uso. Nunca inventar valores nem preencher secrets de exemplo com credenciais reais. Os scripts Jenkinsfile, systemd, Nginx, SQL e configurações YAML serão arquivos técnicos normais quando implementados; documentação Markdown permanece somente nos READMEs.
