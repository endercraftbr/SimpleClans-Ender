# Immediate-Consistency Clan State Synchronization Replacement Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Substituir integralmente o sincronismo mutável de clãs e jogadores por um único fluxo transacional, versionado e recuperável, garantindo que nenhuma instância saudável do mesmo `instance.group-id` sirva estado antigo depois de uma mutação confirmada.

**Architecture:** MySQL permanece como fonte autoritativa. Toda mutação compartilhada passa por `ClanStateService`, que fecha o agregado para leitura nas instâncias ativas, grava estado + versão + outbox na mesma transação SQL, publica snapshots imutáveis em Redis Streams e só libera o agregado depois dos ACKs de aplicação. Servidores `full` mantêm a projeção completa do próprio grupo; servidores `events` são observadores read-only de múltiplos `clan-sources` e participam da barreira somente para clãs materializados localmente. Presença, ações remotas, chat/Discord e liga ficam em serviços separados; o antigo reload Pub/Sub de `Clan`/`ClanPlayer`, `ObjectUtils`, `sendUpdate/sendDelete`, gravações periódicas conflitantes e listeners Bungee de estado são removidos.

**Tech Stack:** Java conforme o `pom.xml` vivo no início da execução; Maven Wrapper; Paper/Bukkit; JDBC/HikariCP; MySQL; Redis/Jedis 3.9; Gson; JUnit 5 e Mockito. Não adicionar dependências.

## Global Constraints

- Escopo: runtime `full`, por `instance.group-id`, para todo estado persistido de `sc_clans` e `sc_players`: roster, líder, confiança, cargo, ranks, relações, BB, homes, configurações, KDR e demais campos compartilhados.
- `MySQL + Redis` é obrigatório para multi-instância. `sync.method: none` continua local usando o mesmo serviço; `bungeecord` deixa de sincronizar estado e não pode operar como multi-instância consistente.
- Antes do commit, todas as instâncias `ACTIVE` bloqueiam leituras e mutações do agregado; depois do commit, todas aplicam a versão antes da liberação. Nenhuma leitura pode contornar `ClanStateReadinessGate`.
- Falha antes do commit aborta. Falha depois do commit deixa o agregado `NOT_READY` até recuperação por outbox/snapshot SQL. Não implementar rollback distribuído.
- Uma instância só publica lease `ACTIVE` depois de bootstrap SQL e replay do Stream. Instâncias em startup, recuperação ou incompatíveis não atendem comandos/menus de estado.
- JDBC, Redis, serialização e espera de ACK executam fora da thread principal; Bukkit, Vault, eventos e projeções executam na thread principal.
- Snapshots são imutáveis. `Clan`/`ClanPlayer` podem permanecer projeções mutáveis internas, mas seus mutadores públicos persistentes serão removidos ou reduzidos a hidratação package-private exclusiva do applier.
- Mudança estrutural publica snapshot completo de clã + roster. Mudança de perfil/KDR publica snapshot individual, evitando republicar o roster em eventos frequentes.
- `runtime: events` não abre `StorageManager`, não escreve `sc_clans`/`sc_players` e não replica grupos completos. Ele mantém a escolha `active-clan` em SQLite e observa no Redis apenas agregados materializados dos `clan-sources` configurados.
- Um servidor `events` publica lease `EVENT_OBSERVER` separado em cada grupo de origem, mas só entra no conjunto obrigatório de uma barreira quando registrou interesse naquele `clanId`. Ao perder o último jogador/consumidor local do espelho, remove esse interesse.
- Materialização em `events` é fail-closed: registrar observação → verificar ausência de fence → carregar snapshot SQL versionado → verificar novamente fence/latest release → materializar. Redis indisponível ou corrida repetida retorna `ActiveClanStatus.UNAVAILABLE`, nunca um espelho potencialmente antigo.
- Liga, ledger econômico, presença TTL, convites e ações remotas permanecem; qualquer alteração em `sc_clans`/`sc_players` usa a nova porta de escrita.
- Não manter dual-write, fallback silencioso, flags temporárias, adaptadores deprecated ou compatibilidade rolling. O mesmo JAR será implantado simultaneamente em todas as instâncias.
- O worktree está sujo. Antes de editar cada arquivo, executar `git diff -- <arquivo>`; integrar sem reverter mudanças do usuário e usar `git add -p` nos arquivos compartilhados.
- Verificar `pom.xml`, `JAVA_HOME` e release vivos antes de testar. Não alterar toolchain ou dependências neste plano.
- Cada task usa red-green-refactor. Não deixar `TODO`, classe sem consumidor, símbolo de mensagem legado ou coluna obsoleta no final.

---

## Milestone 1 — Contratos e caracterização

### Task 1: Congelar o bug e inventariar todas as escritas

**Files:**
- Create: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/state/LegacyClanReloadRegressionTest.java`
- Create: `docs/superpowers/plans/2026-07-11-clan-state-mutation-inventory.md`
- Inspect: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/Clan.java`
- Inspect: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/ClanPlayer.java`
- Inspect: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/managers/StorageManager.java`
- Inspect: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/managers/ClanManager.java`
- Inspect: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/managers/RequestManager.java`
- Inspect: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/commands/`
- Inspect: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/tasks/`

- [ ] Criar teste com clã `A,B`, simular `retrieveOneClan(tag)` sem roster + `ObjectUtils.updateFields` e provar que o roster é apagado e só o jogador recarregado no join reaparece.
- [ ] Executar `\.mvnw.cmd -Dtest=LegacyClanReloadRegressionTest test`; esperado: teste de caracterização verde demonstrando o defeito atual.
- [ ] Executar:

```powershell
rg -n "updateClan\(|updateClanPlayer\(|updateClanPlayerMembership\(|addPlayerToClan\(|removePlayerFromClan\(|\.promote\(|\.demote\(|setTrusted\(|setRank\(|sendUpdate\(|sendDelete\(" src/main/java/net/sacredlabyrinth/phaed/simpleclans
rg -n "INSERT INTO|UPDATE .*sc_|DELETE FROM|executeUpdate\(|prepareStatement\(" src/main/java/net/sacredlabyrinth/phaed/simpleclans
```

- [ ] Registrar cada ocorrência no inventário com arquivo/método, agregado (`CLAN`/`PLAYER`), efeitos Bukkit, mutation nova e teste de cobertura. Terminar com contagem total e nenhuma linha “a decidir”.
- [ ] Commit: `git commit -m "test: characterize legacy clan state desync"`.

### Task 2: Definir contratos imutáveis e versionados

**Files:**
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/state/ClanStateSnapshot.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/state/ClanMemberSnapshot.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/state/PlayerStateSnapshot.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/state/StateAggregate.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/state/StateAggregateType.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/state/StateEvent.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/state/StateEventType.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/state/StateMutationResult.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/state/StateMutationStatus.java`
- Create: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/state/StateContractsTest.java`

**Interfaces:**

```java
public enum StateAggregateType { CLAN, PLAYER }
public enum StateEventType { FENCE, SNAPSHOT, DELETE, RELEASE }
public enum StateMutationStatus { APPLIED, REJECTED, UNAVAILABLE, COMMITTED_NOT_CONVERGED }

public final class StateEvent {
    public static final int SCHEMA_VERSION = 1;
    public UUID getEventId();
    public String getGroupId();
    public StateAggregate getAggregate();
    public long getStateVersion();
    public StateEventType getType();
    public String getPayloadJson();
    public long getCreatedAtEpochMillis();
}
```

- [ ] Escrever testes vermelhos para cópia defensiva, `groupId` vazio, versão/IDs inválidos, schema desconhecido e round-trip JSON de todos os campos persistidos.
- [ ] Executar `\.mvnw.cmd -Dtest=StateContractsTest test`; esperado: falha de compilação.
- [ ] Implementar DTOs sem Bukkit ou entidades mutáveis. `ClanStateSnapshot` contém todos os campos de `sc_clans`, versão e roster estrutural completo. `ClanMemberSnapshot` é o único dono de `clan`, `leader`, `trusted`, `rank` e datas estruturais. `PlayerStateSnapshot` contém somente os campos não estruturais de `sc_players` (estatísticas, locale, flags, last_seen e histórico), com versão própria; nunca transporta membership.
- [ ] Reexecutar o teste; esperado: `BUILD SUCCESS`.
- [ ] Commit: `git commit -m "feat: define versioned clan state contracts"`.

---

## Milestone 2 — Persistência autoritativa

### Task 3: Criar schema versionado e outbox transacional

**Files:**
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/state/ClanStateSchema.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/managers/StorageManager.java`
- Create: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/state/ClanStateSchemaTest.java`

**Schema final:**

```sql
ALTER TABLE sc_clans ADD COLUMN state_version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE sc_players ADD COLUMN state_version BIGINT NOT NULL DEFAULT 0;
CREATE TABLE sc_state_outbox (
  event_id VARCHAR(36) PRIMARY KEY,
  group_id VARCHAR(64) NOT NULL,
  aggregate_type VARCHAR(16) NOT NULL,
  aggregate_id VARCHAR(64) NOT NULL,
  state_version BIGINT NOT NULL,
  event_type VARCHAR(16) NOT NULL,
  schema_version INT NOT NULL,
  payload LONGTEXT NOT NULL,
  created_at BIGINT NOT NULL,
  published_at BIGINT NULL,
  stream_id VARCHAR(64) NULL,
  attempts INT NOT NULL DEFAULT 0,
  last_error TEXT NULL,
  UNIQUE (group_id, aggregate_type, aggregate_id, state_version, event_type)
);
```

- [ ] Testar banco novo, migração de `membership_version`, segunda execução idempotente, índices e falha fatal no startup Redis se o schema não concluir.
- [ ] Executar `\.mvnw.cmd -Dtest=ClanStateSchemaTest test`; esperado: vermelho.
- [ ] Implementar DDL em classe isolada usando `DatabaseMetaData`; `StorageManager` apenas chama `migrate` no bootstrap `full`.
- [ ] Copiar `membership_version` para `state_version`; remover a coluna antiga apenas na Task 17, depois dos consumidores.
- [ ] Reexecutar e commit: `git commit -m "feat: add clan state versions and transactional outbox"`.

### Task 4: Implementar repositório transacional de estado

**Files:**
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/state/ClanStateRepository.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/state/JdbcClanStateRepository.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/state/StateCommit.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/state/OutboxRecord.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/state/ClanStateCommand.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/state/PlayerStateCommand.java`
- Create: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/state/JdbcClanStateRepositoryTest.java`

**Interface:**

```java
public interface ClanStateRepository {
    StateCommit mutateClan(ClanStateCommand command) throws SQLException;
    List<StateCommit> mutateClans(List<ClanStateCommand> commands) throws SQLException;
    StateCommit mutatePlayer(PlayerStateCommand command) throws SQLException;
    Optional<ClanStateSnapshot> loadClan(long clanId) throws SQLException;
    Optional<PlayerStateSnapshot> loadPlayer(UUID uuid) throws SQLException;
    List<ClanStateSnapshot> loadAllClans() throws SQLException;
    List<PlayerStateSnapshot> loadAllPlayers() throws SQLException;
    List<OutboxRecord> findUnpublished(int limit) throws SQLException;
    void markPublished(UUID eventId, String streamId) throws SQLException;
    void markPublishFailure(UUID eventId, String error) throws SQLException;
}
```

- [ ] Testar `SELECT ... FOR UPDATE` no MySQL, incremento monotônico, snapshot + outbox na mesma transação, rollback total, versão esperada, delete/tombstone e ordem do outbox.
- [ ] Executar `\.mvnw.cmd -Dtest=JdbcClanStateRepositoryTest test`; esperado: vermelho.
- [ ] Implementar uma conexão por transação com `autoCommit=false`. `mutateClans` ordena ids, bloqueia e grava todos na mesma conexão/transação. Não usar `DBCore.executeUpdate`, pois ele pode despachar async e quebrar o limite transacional.
- [ ] Relê o snapshot na mesma conexão, insere outbox e só então faz commit; conflito retorna resultado tipado e nunca sobrescreve versão nova.
- [ ] Reexecutar e commit: `git commit -m "feat: persist clan state and outbox atomically"`.

---

## Milestone 3 — Redis Streams e barreira forte

### Task 5: Definir transporte e harness determinístico

**Files:**
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/sync/state/ClanStateTransport.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/sync/state/InstanceLease.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/sync/state/StateInstanceRole.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/sync/state/StateEventHandler.java`
- Create: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/sync/state/InMemoryClanStateTransport.java`
- Create: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/sync/state/ClanStateTransportContractTest.java`

```java
public interface ClanStateTransport extends AutoCloseable {
    void start(StateEventHandler handler);
    CompletableFuture<Set<InstanceLease>> requiredInstances(StateAggregate aggregate);
    CompletableFuture<Boolean> acquireWriteLock(StateAggregate aggregate, UUID token, Duration ttl);
    CompletableFuture<Void> renewWriteLock(StateAggregate aggregate, UUID token, Duration ttl);
    CompletableFuture<Void> releaseWriteLock(StateAggregate aggregate, UUID token);
    CompletableFuture<String> publish(StateEvent event);
    CompletableFuture<Void> acknowledge(UUID eventId, String serverId, long version);
    CompletableFuture<Set<String>> acknowledgements(UUID eventId);
    CompletableFuture<Void> publishLease(InstanceLease lease);
    CompletableFuture<Void> removeLease(String serverId);
    CompletableFuture<Void> observe(StateAggregate aggregate, String serverId);
    CompletableFuture<Void> stopObserving(StateAggregate aggregate, String serverId);
    CompletableFuture<Boolean> hasOpenFence(StateAggregate aggregate);
    CompletableFuture<Long> latestReleasedVersion(StateAggregate aggregate);
}
```

`StateInstanceRole` possui `FULL` e `EVENT_OBSERVER`. `requiredInstances` devolve todos os leases `FULL` do grupo mais somente observers vivos registrados para o agregado solicitado; um observer nunca atrasa mutações de clãs que não materializou.

- [ ] Criar contract test para isolamento de grupo, lock tokenizado, lease/expiração, fan-out, ACK idempotente e ordem.
- [ ] Executar `\.mvnw.cmd -Dtest=ClanStateTransportContractTest test`; esperado: vermelho.
- [ ] Implementar harness in-memory reutilizável por todos os testes de três instâncias.
- [ ] Reexecutar e commit: `git commit -m "feat: define durable clan state transport"`.

### Task 6: Implementar Redis Stream com um consumer group por servidor

**Files:**
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/sync/state/RedisStreamClanStateTransport.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/sync/state/RedisStateKeys.java`
- Create: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/sync/state/RedisStateKeysTest.java`
- Create: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/sync/state/RedisStreamClanStateTransportIT.java`

**Namespace v3:**

```text
simpleclans:state:v3:{groupId}:events
simpleclans:state:v3:{groupId}:instances:{serverId}
simpleclans:state:v3:{groupId}:locks:{aggregateType}:{aggregateId}
simpleclans:state:v3:{groupId}:acks:{eventId}
simpleclans:state:v3:{groupId}:observers:{aggregateType}:{aggregateId}
simpleclans:state:v3:{groupId}:released:{aggregateType}:{aggregateId}
```

- [ ] Testar validação/escaping das chaves e ausência de colisão entre grupos.
- [ ] Criar consumer group `sc-state-{serverId}` com `MKSTREAM`; grupos distintos garantem broadcast para todos os servidores. Consumir `>` e pendências próprias após reconnect; `XACK` somente após aplicação.
- [ ] Implementar lease e locks com `SET NX PX` e Lua compare-and-renew/delete pelo token. Lease contém server/group, `StateInstanceRole`, build fingerprint, schema, status e timestamp. Observações são sets vinculados ao lease: membros cujo lease expirou são ignorados e removidos na manutenção assíncrona.
- [ ] Publicar `RELEASE` e atualizar a chave `released:{aggregate}` na mesma operação Lua; `latestReleasedVersion` nunca pode avançar sem que o evento correspondente exista no Stream.
- [ ] Rejeitar `server-id` duplicado vivo, grupo errado e build/schema incompatível. Não usar `SCAN` no hot path.
- [ ] Executar:

```powershell
.\mvnw.cmd -Dtest=RedisStateKeysTest test
$env:REDIS_TEST_URI='redis://127.0.0.1:6379'; .\mvnw.cmd -Dtest=RedisStreamClanStateTransportIT test
```

- [ ] O IT usa `@EnabledIfEnvironmentVariable`; sem URI, só ele é skipped. Commit: `git commit -m "feat: broadcast clan state through redis streams"`.

### Task 7: Implementar readiness, fence pré-commit e ACK pós-commit

**Files:**
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/sync/state/ClanStateReadinessGate.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/sync/state/StateSyncBarrier.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/sync/state/BarrierResult.java`
- Create: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/sync/state/StateSyncBarrierTest.java`

**Protocolo obrigatório:**

```text
1. Acquire lock e capturar `requiredInstances(aggregate)`.
2. Publicar FENCE(eventId, aggregate, expectedVersion + 1).
3. Cada instância marca aggregate NOT_READY e ACKa FENCE.
4. Somente após todos os ACKs executar a transação SQL.
5. Publicar SNAPSHOT do outbox commitado.
6. Cada instância aplica exatamente essa versão e ACKa SNAPSHOT.
7. Publicar RELEASE, marcar READY e liberar lock.
```

- [ ] Testar instância `FULL` lenta sem leitura stale; observer materializado entrando na barreira; observer não relacionado excluído; falha pré-commit sem chamar repository; falha pós-commit retornando `COMMITTED_NOT_CONVERGED`; lease expirada; join durante barreira; perda de lock e ACK atrasado.
- [ ] Executar `\.mvnw.cmd -Dtest=StateSyncBarrierTest test`; esperado: vermelho.
- [ ] Implementar estados `READY`, `FENCED`, `RECOVERING`, `INCOMPATIBLE` e `requireReadable/requireWritable`.
- [ ] `RELEASE` só libera quando `appliedVersion >= releaseVersion`. Fence expirado nunca libera sozinho: recarrega SQL antes.
- [ ] Reexecutar e commit: `git commit -m "feat: gate clan state with strong sync barriers"`.

### Task 8: Entregar outbox, recuperar crash e detectar lacunas

**Files:**
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/sync/state/StateOutboxDispatcher.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/sync/state/StateEventConsumer.java`
- Create: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/sync/state/StateOutboxDispatcherTest.java`
- Create: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/sync/state/StateEventConsumerTest.java`

- [ ] Testar crash commit→XADD, XADD duplicado, falha ao marcar published, evento antigo, versão `current+1`, lacuna `> current+1`, tombstone e schema desconhecido.
- [ ] Executar `\.mvnw.cmd -Dtest=StateOutboxDispatcherTest,StateEventConsumerTest test`; esperado: vermelho.
- [ ] Usar `event_id` para idempotência. Aplicar na thread Bukkit; ACK somente após sucesso. Lacuna bloqueia o agregado e recarrega snapshot SQL.
- [ ] Repetir unpublished em ordem, com backoff limitado pelos intervalos atuais de reconnect; nunca descartar evento após número fixo de tentativas.
- [ ] Reexecutar e commit: `git commit -m "feat: recover clan state delivery through outbox"`.

---

## Milestone 4 — Projeção local e API única de escrita

### Task 9: Aplicar snapshots completos sem reflexão

**Files:**
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/state/ClanStateProjection.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/state/BukkitClanStateProjection.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/managers/ClanManager.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/Clan.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/ClanPlayer.java`
- Create: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/state/BukkitClanStateProjectionTest.java`

```java
public interface ClanStateProjection {
    long versionOf(StateAggregate aggregate);
    void replace(ClanStateSnapshot snapshot);
    void replace(PlayerStateSnapshot snapshot);
    void delete(StateAggregate aggregate, long version);
}
```

- [ ] Testar roster `A,B,C` substituindo `A,B`, índices UUID/nome/tag, transferência de membro, offline, delete, evento velho/duplicado e GUI vendo roster completo.
- [ ] Executar `\.mvnw.cmd -Dtest=BukkitClanStateProjectionTest test`; esperado: vermelho.
- [ ] Criar hidratação package-private explícita em `Clan`/`ClanPlayer`; preservar identidade quando necessária, mas substituir conteúdo/índices como uma unidade na thread principal.
- [ ] Remover qualquer uso de reflection merge neste novo caminho.
- [ ] Reexecutar e commit: `git commit -m "feat: replace local clan projections atomically"`.

### Task 10: Implementar `ClanStateService` como única porta de mutação

**Files:**
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/state/ClanStateService.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/state/DefaultClanStateService.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/state/LocalClanStateCoordinator.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/state/RedisClanStateCoordinator.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/state/ClanStateMutations.java`
- Create: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/state/DefaultClanStateServiceTest.java`

```java
public interface ClanStateService {
    CompletionStage<StateMutationResult> createClan(CreateClanMutation mutation);
    CompletionStage<StateMutationResult> disbandClan(DisbandClanMutation mutation);
    CompletionStage<StateMutationResult> addMember(AddMemberMutation mutation);
    CompletionStage<StateMutationResult> removeMember(RemoveMemberMutation mutation);
    CompletionStage<StateMutationResult> promote(PromoteMemberMutation mutation);
    CompletionStage<StateMutationResult> demote(DemoteMemberMutation mutation);
    CompletionStage<StateMutationResult> setTrusted(SetTrustedMutation mutation);
    CompletionStage<StateMutationResult> assignRank(AssignRankMutation mutation);
    CompletionStage<StateMutationResult> updateClan(UpdateClanMutation mutation);
    CompletionStage<StateMutationResult> updatePlayer(UpdatePlayerMutation mutation);
}
```

`ClanStateMutations.java` contém os dez DTOs imutáveis citados na interface (`CreateClanMutation` até `UpdatePlayerMutation`) como tipos estáticos, evitando dez arquivos triviais. `ClanStateCommand` e `PlayerStateCommand` são representações internas JDBC e não vazam para commands Bukkit.

- [ ] Testar thread boundaries, expected version, evento Bukkit cancelável pré-transação, efeitos pós-commit exactly-once, fluxo local e fluxo Redis completo.
- [ ] Executar `\.mvnw.cmd -Dtest=DefaultClanStateServiceTest test`; esperado: vermelho.
- [ ] Injetar repository, coordinator, projection, executores JDBC/Bukkit e publisher; não acessar `SimpleClans` estaticamente.
- [ ] Nunca alterar projeção antes do commit. Status e erro são tipados; mensagem de sucesso só cabe em `APPLIED`.
- [ ] Reexecutar e commit: `git commit -m "feat: centralize clan state mutations"`.

---

## Milestone 5 — Migração de todos os consumidores

### Task 11: Migrar membership, liderança, confiança, cargos e requests

**Files:**
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/commands/clan/ClanCommands.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/commands/clan/LeaderCommands.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/commands/clan/RankCommand.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/commands/staff/StaffCommands.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/managers/RequestManager.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/managers/ClanManager.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/conversation/ResignPrompt.java`
- Create: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/state/ClanMembershipConsistencyTest.java`

- [ ] Testar invite/accept cross-server, troca de servidor, kick, resign, purge, promote/admin promote, demote, trust/untrust, rank e votação distribuída. Comparar versão e snapshot de três projeções após cada sucesso.
- [ ] Executar `\.mvnw.cmd -Dtest=ClanMembershipConsistencyTest test`; esperado: vermelho.
- [ ] Cada caller cria mutation com UUID, actor, motivo e expectedVersion; aguarda `CompletionStage` sem bloquear Bukkit.
- [ ] Convites/votos Redis continuam coordenando presença/decisão, mas a aplicação final chama o novo serviço uma única vez.
- [ ] Reexecutar e commit: `git commit -m "refactor: route membership through clan state service"`.

### Task 12: Migrar metadados, relações, homes, BB e tarefas

**Files:**
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/Clan.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/commands/clan/BbCommand.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/commands/clan/ClanCommands.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/commands/staff/BbCommand.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/commands/staff/StaffCommands.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/tasks/CollectFeeTask.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/tasks/CollectUpkeepTask.java`
- Create: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/state/ClanMetadataConsistencyTest.java`

- [ ] Testar toda mutação `sc_clans` inventariada: tag/nome/color, FF, verified, aliados/rivais, BB, ranks, war/language/home flags, fee/upkeep metadata e disband.
- [ ] Relações e transferências de dois clãs adquirem locks em ordem crescente de clan id, fenceiam ambos e persistem ambos na mesma transação via `mutateClans`.
- [ ] Executar `\.mvnw.cmd -Dtest=ClanMetadataConsistencyTest test`; esperado: vermelho.
- [ ] Remover persistência dos setters; callers usam mutations. Preservar ledger/claim econômico e só rotear o estado associado.
- [ ] Reexecutar e commit: `git commit -m "refactor: route clan metadata through state service"`.

### Task 13: Migrar perfil, KDR, locale, chat state e salvamento periódico

**Files:**
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/ClanPlayer.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/commands/general/GeneralCommands.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/commands/clan/ChatCommand.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/commands/clan/AllyChatCommand.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/listeners/SCPlayerListener.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/managers/PermissionsManager.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/managers/StorageManager.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/SimpleClans.java`
- Create: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/state/PlayerStateConsistencyTest.java`

- [ ] Testar kills/deaths concorrentes, last_seen, locale, flags, packed past clans, resign count, chat/mute e update de profile atrasado sem sobrescrever membership.
- [ ] Executar `\.mvnw.cmd -Dtest=PlayerStateConsistencyTest test`; esperado: vermelho.
- [ ] Separar command de perfil e command estrutural. KDR nunca escreve membership obtido da cache.
- [ ] Remover `modifiedClanPlayers`, `modifiedClans` e `saveModified`; outbox é o único buffer durável. Shutdown drena outbox com timeout limitado.
- [ ] Reexecutar e commit: `git commit -m "refactor: persist player state through versioned snapshots"`.

---

## Milestone 6 — Bootstrap, leitura protegida e operação

### Task 14: Compor runtime, bootstrap e reconnect sem janela stale

**Files:**
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/sync/state/ClanStateRuntime.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/SimpleClans.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/managers/SyncSettingsManager.java`
- Modify: `src/main/resources/sync.yml`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/ui/InventoryController.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/commands/SCCommandManager.java`
- Create: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/sync/state/ClanStateRuntimeTest.java`

- [ ] Testar ordem: schema → carga SQL → criação/replay do consumer group → comparação de versões → lease `ACTIVE` → comandos/menus liberados.
- [ ] Auditar os reads do inventário, incluindo `ClanManager`, menus, chat, friendly fire, permissions, placeholders e listeners. Cada read no runtime `full` passa pelo gate ou usa uma view validada; durante `FENCED`, a ação é adiada/cancelada com status de sincronização.
- [ ] Cobrir Redis offline no startup, reconnect, server-id duplicado, grupo diferente e build/schema divergente.
- [ ] Executar `\.mvnw.cmd -Dtest=ClanStateRuntimeTest test`; esperado: vermelho.
- [ ] `ClanStateRuntime` possui start/stop e compõe todos os componentes somente em runtime `full`. Um interceptor único de comandos/menus consulta readiness.
- [ ] Derivar namespace de `sync.redis.channel + instance.group-id`; reutilizar reconnect/refresh/TTL existentes. Validar Redis + MySQL + IDs não vazios.
- [ ] Mensagens distinguem startup, sincronização em curso e indisponibilidade. `bungeecord` é documentado como transporte sem state sync.
- [ ] Reexecutar `\.mvnw.cmd -Dtest=ClanStateRuntimeTest,SyncSettingsManagerTest test` e commit `feat: bootstrap clan state before serving reads`.

### Task 15: Integrar servidores `events` como observadores read-only seletivos

**Files:**
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/activeclan/EventClanStateObserver.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/activeclan/ConsistentRemoteClanSnapshotLoader.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/activeclan/RemoteClanSnapshotSource.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/activeclan/RemoteClanDirectory.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/activeclan/ActiveClanMirrorRegistry.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/activeclan/DefaultActiveClanService.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/listeners/ActiveClanPlayerListener.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/SimpleClans.java`
- Create: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/activeclan/EventClanStateObserverTest.java`
- Create: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/activeclan/ConsistentRemoteClanSnapshotLoaderTest.java`
- Create: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/activeclan/EventRuntimeImmediateConsistencyTest.java`

**Interfaces:**

```java
public final class EventClanStateObserver implements AutoCloseable {
    public CompletionStage<ClanStateSnapshot> observeAndLoad(
            String groupId, long clanId, UUID localConsumer);
    public void release(String groupId, long clanId, UUID localConsumer);
    public boolean isReadable(String groupId, long clanId);
    public void onStateEvent(StateEvent event);
}

public final class ConsistentRemoteClanSnapshotLoader {
    public CompletionStage<ClanStateSnapshot> loadConsistent(
            String groupId, long clanId);
}

public interface RemoteClanSnapshotSource {
    CompletionStage<ClanStateSnapshot> loadClanSnapshot(String groupId, long clanId);
}

// Adicionar ao ActiveClanMirrorRegistry:
public void replaceSnapshot(String groupId, ClanStateSnapshot snapshot);
public void markUnreadable(String groupId, long clanId, long fencedVersion);
public boolean markReadable(String groupId, long clanId, long releasedVersion);
```

- [ ] **Step 1: Escrever testes vermelhos do registro seletivo**

Cobrir ref-count por `localConsumer`, dois jogadores usando o mesmo clã, troca de clã, logout do último consumidor, leases `EVENT_OBSERVER` por grupo e ausência de observação para clãs apenas listados no menu.

- [ ] **Step 2: Executar e confirmar a falha**

```powershell
.\mvnw.cmd -Dtest=EventClanStateObserverTest test
```

Expected: falha de compilação porque observer, lease role e métodos de observação ainda não estão integrados.

- [ ] **Step 3: Implementar materialização consistente**

`observeAndLoad` executa exatamente: incrementar ref-count local; `transport.observe`; rejeitar fence aberto; carregar `ClanStateSnapshot` pelo pool MySQL do `groupId`; consultar `latestReleasedVersion`; rejeitar se o snapshot for mais antigo; verificar novamente fence; materializar somente se ambas as verificações forem estáveis. Repetir no máximo três vezes; depois devolver `ActiveClanStatus.UNAVAILABLE` pelo caller, sem reutilizar espelho anterior.

- [ ] **Step 4: Testar corridas de materialização**

`ConsistentRemoteClanSnapshotLoaderTest` injeta fence antes da leitura, entre SQL e verificação final, release mais novo que o snapshot e Redis indisponível. Em todos os casos, nunca retorna estado stale; sucesso exige `snapshot.stateVersion >= latestReleasedVersion` e ausência de fence nas duas verificações.

```powershell
.\mvnw.cmd -Dtest=ConsistentRemoteClanSnapshotLoaderTest test
```

Expected: `BUILD SUCCESS` depois da implementação.

- [ ] **Step 5: Aplicar Stream somente aos mirrors observados**

`onStateEvent` ignora outros grupos/agregados. Para `FENCE`, marca o mirror ilegível antes do ACK. Para `SNAPSHOT`, chama `ActiveClanMirrorRegistry.replaceSnapshot` na thread Bukkit e ACKa a versão aplicada. Para `RELEASE`, libera somente se a versão local for suficiente. `DELETE` desmonta o mirror e faz `ActiveClanService` retornar `NO_CLAN` na próxima resolução.

- [ ] **Step 6: Integrar lifecycle do jogador e runtime**

`DefaultActiveClanService.ensureActiveClan` usa `observeAndLoad` antes de anexar o mirror. `ActiveClanPlayerListener` chama `release` no quit, troca de seleção e desmontagem. `SimpleClans` no runtime `events` inicia um consumer group por `clan-source`, publica leases `EVENT_OBSERVER` e nunca cria `StorageManager`, `ClanStateService` de escrita ou projeção completa.

- [ ] **Step 7: Provar consistência durante gameplay de eventos**

`EventRuntimeImmediateConsistencyTest` monta uma instância `full` e uma `events`: materializa um clã, inicia promote/kick/disband na origem, confirma que chat/friendly-fire/entrada no evento ficam bloqueados durante `FENCE`, aplica snapshot e confirma que o mirror está atualizado antes do `RELEASE`. Um clã não materializado não inclui o servidor de eventos na barreira.

```powershell
.\mvnw.cmd -Dtest=EventClanStateObserverTest,ConsistentRemoteClanSnapshotLoaderTest,EventRuntimeImmediateConsistencyTest test
```

Expected: `BUILD SUCCESS`, sem consulta Redis/SQL na thread Bukkit e sem ACK de observers para agregados não materializados.

- [ ] **Step 8: Commit**

```powershell
git add src/main/java/net/sacredlabyrinth/phaed/simpleclans/activeclan src/test/java/net/sacredlabyrinth/phaed/simpleclans/activeclan
git add -p src/main/java/net/sacredlabyrinth/phaed/simpleclans/listeners/ActiveClanPlayerListener.java src/main/java/net/sacredlabyrinth/phaed/simpleclans/SimpleClans.java
git commit -m "feat: synchronize materialized event clan mirrors"
```

### Task 16: Expor diagnóstico operacional mínimo

**Files:**
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/sync/state/ClanStateHealth.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/commands/staff/StaffCommands.java`
- Modify: `src/main/resources/messages.properties`
- Modify: `src/main/resources/messages_pt_BR.properties`
- Create: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/sync/state/ClanStateHealthTest.java`

- [ ] Testar snapshot de saúde: status, server/group, schema, role `FULL`/`EVENT_OBSERVER`, quantidade de mirrors observados por origem, leases, stream lag, outbox pendente, aggregates fenced/recovering e último erro, sem URI/credenciais.
- [ ] Implementar `/clan admin syncstatus`; a saída identifica qual servidor não aplicou qual versão.
- [ ] Não criar “forçar sucesso”. Permitir apenas reload seguro de snapshot SQL para aggregate `RECOVERING`.
- [ ] Executar `\.mvnw.cmd -Dtest=ClanStateHealthTest test`; esperado: verde após implementação.
- [ ] Commit: `git commit -m "feat: expose clan state synchronization health"`.

---

## Milestone 7 — Remoção integral do legado

### Task 17: Apagar Pub/Sub de estado, Bungee state sync e código morto

**Files:**
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/proxy/ProxyManager.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/proxy/RedisManager.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/proxy/BungeeManager.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/proxy/NoOpProxyManager.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/proxy/redis/RedisSyncMessageType.java`
- Delete: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/proxy/listeners/Update.java`
- Delete: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/proxy/listeners/UpdateClan.java`
- Delete: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/proxy/listeners/UpdateClanPlayer.java`
- Delete: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/proxy/listeners/DeleteClan.java`
- Delete: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/proxy/listeners/DeleteClanPlayer.java`
- Delete: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/utils/ObjectUtils.java`
- Delete: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/utils/ObjectUtilsTest.java`
- Delete: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/state/LegacyClanReloadRegressionTest.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/managers/StorageManager.java`
- Create: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/state/NoLegacyStateSyncTest.java`

- [ ] Remover de `ProxyManager` e implementações os quatro métodos `sendUpdate/sendDelete` de `Clan`/`ClanPlayer`.
- [ ] Remover tipos `CLAN_CHANGED`, `CLAN_DELETED`, `CLANPLAYER_CHANGED`, `CLANPLAYER_DELETED`, `reloadClan`, `reloadClanPlayer` e branches associadas.
- [ ] Manter no transporte antigo apenas presença, action request/response, chat/Discord, broadcast e invalidação de liga ainda consumidos; não deixar fachada vazia.
- [ ] Apagar reflection merge, `ObjectUtils`, testes e listeners Bungee Update/Delete; preservar Broadcast/Chat/Message/PlayerList/GetServer se usados.
- [ ] Apagar métodos `StorageManager.updateClan*` substituídos, modified sets e `saveModified`.
- [ ] Remover todos os usos de `membership_version` e executar migração final de drop após validar `state_version`; não manter fallback.
- [ ] Remover mutadores públicos persistentes de `Clan`/`ClanPlayer` sem caller e qualquer getter/setter exclusivo do legado.
- [ ] `NoLegacyStateSyncTest` lê os fontes e proíbe todos os símbolos acima, sem allowlist.
- [ ] Executar e exigir zero ocorrências:

```powershell
rg -n "ObjectUtils|CLAN_CHANGED|CLAN_DELETED|CLANPLAYER_CHANGED|CLANPLAYER_DELETED|reloadClan\(|reloadClanPlayer\(|modifiedClans|modifiedClanPlayers|membership_version" src/main/java src/test/java src/main/resources
rg -n "sendUpdate\(|sendDelete\(" src/main/java/net/sacredlabyrinth/phaed/simpleclans
rg -n "updateClan\(|updateClanPlayer\(|updateClanPlayerMembership\(" src/main/java/net/sacredlabyrinth/phaed/simpleclans
.\mvnw.cmd -Dtest=NoLegacyStateSyncTest test
```

- [ ] Commit: `git commit -m "refactor: remove legacy clan state synchronization"`.

### Task 18: Provar convergência, recuperação e implantação

**Files:**
- Create: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/sync/state/ThreeInstanceStateConsistencyTest.java`
- Create: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/sync/state/StateSyncFailureRecoveryTest.java`
- Modify: `wiki/how-to-setup/runtime-and-sync.md`
- Modify: `docs/superpowers/plans/2026-07-11-clan-state-mutation-inventory.md`

- [ ] Criar três repositories/projections independentes compartilhando banco e `InMemoryClanStateTransport`.
- [ ] Cobrir create, invite/accept, transfer, promote/demote, kick/resign/disband, metadata, KDR e duas escritas concorrentes. Em cada `APPLIED`, versões e snapshots são iguais nas três instâncias.
- [ ] Injetar queda entre fence, commit, outbox, publish, apply, ACK e release; Redis/MySQL offline; observer de eventos offline durante materialização e durante fence; lease expirada; evento duplicado; Stream truncado; reconnect e troca rápida de servidor.
- [ ] Aceitação de falha: operação não commitada, todas convergentes, ou aggregate bloqueado — nunca leitura stale.
- [ ] Executar suíte focada:

```powershell
.\mvnw.cmd "-Dtest=*ClanState*,*StateSync*,*StateProjection*,*Consistency*,EventClanStateObserverTest,ConsistentRemoteClanSnapshotLoaderTest,EventRuntimeImmediateConsistencyTest,RedisManagerTest,SyncSettingsManagerTest" test
```

- [ ] Executar validação final:

```powershell
.\mvnw.cmd test
git diff --check
```

- [ ] Marcar 100% do inventário como migrado/coberto. Reexecutar os três `rg` da Task 17. Confirmar que cada classe nova em `state/` e `sync/state/` possui consumidor de produção ou removê-la.
- [ ] Documentar manutenção: backup; parada simultânea; mesmo JAR; uma instância executa schema; iniciar demais; confirmar todas `ACTIVE` e outbox zero; testes cruzados; liberar jogadores.
- [ ] Chaves Redis v2 antigas são apagadas na manutenção ou expiram por TTL; código novo nunca as lê.
- [ ] Commit: `git commit -m "test: verify immediate multi-instance consistency"`.

---

## Acceptance Gates

- [ ] Aceite no `survival-coragem` aparece no roster de todas as quatro instâncias antes da mensagem de sucesso.
- [ ] Durante mutação, comandos e menus mostram “sincronizando” em vez de estado antigo.
- [ ] Redis offline pré-commit rejeita; pós-commit bloqueia até recuperação automática.
- [ ] Restart/reconnect reproduz Stream ou recarrega SQL antes do lease `ACTIVE`.
- [ ] Eventos antigos, duplicados ou fora de ordem não regridem versão; lacunas nunca são ignoradas.
- [ ] Presença, autocomplete, convite/promote remoto, chat/Discord, liga e banco continuam funcionando.
- [ ] Runtime `events` não inicializa storage/escrita de clãs, observa somente mirrors materializados e bloqueia gameplay daquele clã entre `FENCE` e `RELEASE`.
- [ ] Um mirror de eventos recebe promote, kick, mudança de rank e disband antes de voltar a `READY`; clãs não materializados não aguardam ACK do servidor de eventos.
- [ ] Redis indisponível no runtime `events` produz `UNAVAILABLE`, nunca fallback para mirror potencialmente stale.
- [ ] Nenhuma escrita em `sc_clans`/`sc_players` ocorre fora de `ClanStateRepository`.
- [ ] Não restam `sendUpdate/sendDelete`, reload Pub/Sub, reflection merge, modified sets, listener Bungee de estado, `membership_version`, símbolo legado ou classe nova sem consumidor.
- [ ] Suíte focada, `\.mvnw.cmd test` e `git diff --check` passam.

## Out of Scope

- Não substituir ledger bancário, outbox da liga ou persistência SQLite da seleção `active-clan`. A materialização read-only e o lifecycle dos mirrors de eventos entram no escopo para garantir consistência.
- Não oferecer consistência multi-instância sem Redis ou com SQLite.
- Não preservar compatibilidade rolling entre JAR antigo e novo.
- Não introduzir Kafka, Redisson, Testcontainers, outro banco, serviço ou dependência.
