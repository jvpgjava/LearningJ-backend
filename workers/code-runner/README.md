<p align="center"><strong>LearningJ · Code Runner</strong></p>
<p align="center"><em>Execução isolada de código de aluno, em host separado e só após o gate de segurança (F05).</em></p>
<p align="center"><a href="../../README.md">← Voltar ao README principal</a></p>

---

[Arquitetura e critérios comuns](../../README.md). Não é um sexto domínio de negócio. Education mantém desafios, submissões e resultados. Worker consome jobs e executa código não confiável. Não habilitar botão de execução/submissão em produção antes de validar isolamento em host separado. Sem Docker nesta etapa.

## Arquitetura e limites

Supervisor Java 27 ou componente JVM compatível, consumidor Kafka com principal limitado aos topics de submissão, sem acesso a DB de negócio, chaves de IA, SSH administrativo ou storage geral. Worker supervisor recebe jobRef de uso restrito e TTL curto e retira payload de endpoint interno Education autenticado; valida tamanho, versão, linguagem, idempotência. Código submetido roda em sandbox descartável, nunca no supervisor, Jenkins ou host do backend. Não passar credenciais, env vars, sockets ou host filesystem para a sandbox. A sandbox não acessa rede; supervisor é único com egress allowlist para Kafka/Education. Resultado limitado, sanitizado e correlacionado por submissionId/attemptId.

Preferir VM descartável/microVM com isolamento de kernel em host dedicado com virtualização disponível (ex.: KVM). A VPS deve suportar o recurso; se não suportar, usar serviço/host de execução isolado confiável ou adiar execução pública. `systemd`, usuário sem privilégios, namespace, cgroups v2 e seccomp são defesa adicional, não equivalentes a uma fronteira VM confiável. Não executar código arbitrário público apenas com ProcessBuilder ou timeout. Sem acesso ao host, rede, dispositivos ou mounts sensíveis; quotas de CPU, memória, processos, tempo de compilação/execução, disco e stdout/stderr. Limpar ambiente mesmo após erro. Imagens/runtime assinados, patches e linguagens allowlist. Testes de escape e revisão de segurança independentes antes da exposição.

## Fluxo

Education cria submissão QUEUED e publica education.submission.requested.v1. Worker deduplica job/attempt, busca payload autorizado, valida deadline, compila e executa em isolamento. Casos ocultos mantidos no harness confiável fora do ambiente acessível ao código, passando somente entrada necessária; não retornar expected output oculto nem segredos. Vereditos ACCEPTED, WRONG_ANSWER, COMPILE_ERROR, RUNTIME_ERROR, TIME_LIMIT, MEMORY_LIMIT, INTERNAL_ERROR; resultado por education.submission.evaluated.v1. Education valida attempt ativo e registra uma vez; retries apenas em falhas de infraestrutura com limite. Job expirado/cancelado não reabre submissão finalizada.

## Fases

- [ ] **R01 — Viabilidade:** inventário VPS/virtualização, threat model e sandbox descartável, linguagem Java inicial, quotas e políticas de rede. Aceite: comprovar fronteira de isolamento; caso contrário, feature permanece desabilitada.
- [ ] **R02 — Contrato e execução:** Kafka, jobRef, fila limitada, supervisor/harness, compilação e execução, resultados e limpeza; testes de contrato com Education. Aceite: resultados corretos e errados determinísticos, retry/idempotência e stdout limitado.
- [ ] **R03 — Casos e linguagens:** validação de solução de referência, limites e testes extremos, adicionar Python/JS e outras linguagens uma por vez, versões fixas. Aceite: solução válida passa todos os casos; teste oculto não exposto; não aprovar desafio inválido.
- [ ] **R04 — Gate de segurança:** testes autorizados de isolamento, processo em loop, excesso de memória, criação de processos, tentativa de rede/arquivo, timeout e teardown; carga, reinício, jobs duplicados, acesso mínimo a credenciais e auditoria. Aceite: revisão de segurança documentada e todos os limites demonstrados; se falhar, execução pública proibida.
- [ ] **R05 — Operação:** escalabilidade por fila, lag, idade de job, timeout, kill/cleanup, atualização dos runtimes, métricas, alertas e runbook neste README. Aceite: worker pode parar sem afetar aulas e tutor, filas limitadas e recuperação testada.

Comandos de build/teste serão registrados após escolha comprovada do runtime. Testes de segurança somente no host de ensaio autorizado; não rodar payloads perigosos no Jenkins compartilhado.
