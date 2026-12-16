# Global League with Isolated Clan Groups Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Implementar a liga global com identidade `groupId + clanId`, SimpleClans central em modo `league-only`, seleção remota de clã no TitansBattle, bloqueio de 72 horas por origem e entrega idempotente de pontos por outbox durável.

**Architecture:** O SimpleClans passa a ter um módulo de liga independente do armazenamento local de clãs. O `core` é dono do schema e dos períodos; os `node`s mantêm clãs locais e só escrevem pontos do próprio grupo. O TitansBattle consulta as bases locais somente para leitura, fixa um `LeagueClanRef` no participante e entrega uma operação por clã ao `LeaguePointsService`; MySQL é a fonte definitiva e Redis apenas invalida leituras após o commit.

**Tech Stack:** Java 8, Bukkit/Paper, ACF, JDBC/MySQL, Redis/Jedis, JUnit 5 e Mockito no SimpleClans; Java 17, Paper, Bukkit Inventory, HikariCP, JDBC/MySQL, JUnit 5 e Mockito no TitansBattle.

## Global Constraints

- Repositórios envolvidos:
  - SimpleClans: `C:\Users\tanz\Documents\develop\endercraft\2.forked\1.modified\SimpleClans`
  - TitansBattle: `C:\Users\tanz\Documents\develop\endercraft\2.forked\1.modified\TitansBattle-Ender`
- O design aprovado em `docs/superpowers/specs/2026-07-09-global-league-isolated-clan-groups-design.md` é a fonte de verdade. Não reabrir decisões já aprovadas.
- Os novos schemas começam vazios. Não criar migração, fallback ou leitura do ledger global antigo.
- Preservar os bancos locais normais do SimpleClans nos `node`s; o `core` não inicializa `StorageManager` nem `ClanManager`.
- O TitansBattle já possui mudanças locais não relacionadas e alterações em arquivos que também serão tocados por este plano, incluindo `pom.xml`, `BaseGame.java`, `TBCommands.java`, `FreeForAllGame.java`, `TBExpansion.java`, `ConfigManager.java`, `config.yml`, idiomas e testes. Antes de cada edição, inspecionar o diff existente e integrar sem sobrescrever trabalho do usuário.
- Em commits do TitansBattle, usar `git add -p` nos arquivos com alterações preexistentes. Nunca incluir hunks não pertencentes a esta implementação.
- Não adicionar comandos ou GUI para administrar a outbox. Falhas permanentes são tratadas por log explícito e SQL manual.
- Descrições de prêmios são somente visuais. Não manter execução, status de entrega, tabela de reward runs ou eventos Redis de recompensa.
- Nenhum JDBC do `LeaguePointsService` nem das fontes remotas do TitansBattle pode executar na thread principal.
- O SimpleClans compila com `--release 8`; a API pública não pode usar records, sealed types ou APIs posteriores ao Java 8.
- A dependência do SimpleClans no TitansBattle deve usar `2.19.3-SNAPSHOT`. Instalar o SimpleClans localmente antes de testar o TitansBattle.
- Cada task deve terminar com seus testes focados verdes e um commit pequeno no repositório indicado. A validação completa fica para a task final.

---

## Milestone 1 — Contratos e configuração do SimpleClans

### Task 1: Definir papéis da liga e o registro canônico de grupos

**Repository:** SimpleClans

**Files:**
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueRole.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/api/LeagueGroupRegistry.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/ConfiguredLeagueGroupRegistry.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/managers/SyncSettingsManager.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/managers/SettingsManager.java`
- Modify: `src/main/resources/sync.yml`
- Modify: `src/main/resources/config.yml`
- Test: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/managers/SyncSettingsManagerTest.java`
- Create: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/league/ConfiguredLeagueGroupRegistryTest.java`

**Interfaces:**

```java
public enum LeagueRole {
    CORE,
    NODE;

    public static LeagueRole fromConfig(String raw) {
        return "core".equalsIgnoreCase(raw) ? CORE : NODE;
    }
}

public interface LeagueGroupRegistry {
    Optional<String> findDisplayName(String groupId);
    Map<String, String> getGroups();
}
```

Adicionar ao `SyncSettingsManager`:

```java
public LeagueRole getLeagueRole();
public String getGroupId();
public String getLeagueMysqlHost();
public int getLeagueMysqlPort();
public String getLeagueMysqlDatabase();
public String getLeagueMysqlUsername();
public String getLeagueMysqlPassword();
public String getLeagueTablePrefix();
```

- [ ] **Step 1: Escrever testes de configuração que falham**

Cobrir `core` sem `instance.group-id`, `node` sem `group-id`, papel inválido, credenciais globais ausentes e normalização de `groupId` com `trim()` sem alterar caixa silenciosamente.

- [ ] **Step 2: Executar os testes e confirmar a falha**

Run:

```powershell
.\mvnw.cmd -Dtest=SyncSettingsManagerTest,ConfiguredLeagueGroupRegistryTest test
```

Expected: falha de compilação porque os tipos e getters ainda não existem.

- [ ] **Step 3: Implementar papel, getters e validação contextual**

`core` exige `instance.server-id` e todas as chaves `league.mysql.*`; `node` exige também `instance.group-id`. Remover `isRewardMaster()` e a chave `league.reward-master`.

- [ ] **Step 4: Implementar o registro canônico**

Ler somente seções `league.groups.<groupId>.display-name`, rejeitar IDs vazios ou nomes vazios e publicar mapa imutável. O nome visível nunca deve vir da solicitação de pontos.

- [ ] **Step 5: Atualizar os YAMLs padrão**

Usar este contrato em `sync.yml`:

```yaml
instance:
  server-id: survival-01
  group-id: survival

league:
  role: node
  mysql:
    host: localhost
    port: 3306
    database: simpleclans_league
    username: simpleclans_league
    password: ''
    table-prefix: sc_
```

Adicionar a `config.yml`:

```yaml
league:
  enabled: true
  time-zone: America/Sao_Paulo
  groups:
    survival:
      display-name: Survival
    oneblock:
      display-name: OneBlock
```

Remover `league.auto-rewards` e as opções de log/execução, mantendo apenas descrições visuais de posições.

- [ ] **Step 6: Executar testes focados**

Run:

```powershell
.\mvnw.cmd -Dtest=SyncSettingsManagerTest,ConfiguredLeagueGroupRegistryTest test
```

Expected: `BUILD SUCCESS`.

- [ ] **Step 7: Commit**

```powershell
git add src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueRole.java src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/api/LeagueGroupRegistry.java src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/ConfiguredLeagueGroupRegistry.java src/main/java/net/sacredlabyrinth/phaed/simpleclans/managers/SyncSettingsManager.java src/main/java/net/sacredlabyrinth/phaed/simpleclans/managers/SettingsManager.java src/main/resources/sync.yml src/main/resources/config.yml src/test/java/net/sacredlabyrinth/phaed/simpleclans/managers/SyncSettingsManagerTest.java src/test/java/net/sacredlabyrinth/phaed/simpleclans/league/ConfiguredLeagueGroupRegistryTest.java
git commit -m "feat(league): add roles and canonical groups"
```

### Task 2: Criar o contrato público de identidade e pontuação

**Repository:** SimpleClans

**Files:**
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/api/LeagueClanRef.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/api/LeaguePointsRequest.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/api/LeaguePointsStatus.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/api/LeaguePointsResult.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/api/LeaguePointsService.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/Clan.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/managers/StorageManager.java`
- Create: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/league/api/LeagueClanRefTest.java`
- Create: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/league/api/LeaguePointsRequestTest.java`
- Create: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/managers/StorageManagerClanIdentityTest.java`

**Interfaces:**

```java
public final class LeagueClanRef {
    private final String groupId;
    private final long clanId;
    private final String clanTagSnapshot;
    private final String clanNameSnapshot;

    // equals/hashCode usam somente groupId + clanId.
}

public final class LeaguePointsRequest {
    private final LeagueClanRef clan;
    private final int pointsDelta;
    private final LeagueScope scope;
    private final String reason;
    private final String createdBy;
    private final String operationKey;
}

public enum LeaguePointsStatus {
    APPLIED,
    ALREADY_APPLIED,
    CONFLICT,
    REJECTED,
    TRANSIENT_FAILURE
}

public interface LeaguePointsService {
    CompletionStage<LeaguePointsResult> submit(LeaguePointsRequest request);
}
```

- [ ] **Step 1: Escrever testes de valor que falham**

Cobrir igualdade com snapshots diferentes, separação da mesma tag entre grupos, `clanId > 0`, delta diferente de zero, razão/criador/chave não vazios e lista imutável de entradas no resultado.

- [ ] **Step 2: Executar os testes e confirmar a falha**

Run:

```powershell
.\mvnw.cmd -Dtest=LeagueClanRefTest,LeaguePointsRequestTest test
```

Expected: falha de compilação pelos tipos ausentes.

- [ ] **Step 3: Implementar os tipos públicos Java 8**

Manter construtores e getters explícitos. `LeaguePointsResult` deve expor `status`, cópia imutável de `entries` e `messageKey`; não expor `SQLException` na API.

- [ ] **Step 4: Persistir o ID local estável em `Clan`**

Adicionar `long databaseId` com getter package/public de leitura e setter usado pelo storage. Em `retrieveClans` e `retrieveOneClan`, preencher `res.getLong("id")`. Extrair um helper package-private `insertClan(Connection, Clan)` para permitir teste JDBC focado. No insert, usar `PreparedStatement.RETURN_GENERATED_KEYS` e preencher o ID somente após sucesso; não inferir identidade por tag.

```java
try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
    bindClan(statement, clan);
    statement.executeUpdate();
    try (ResultSet keys = statement.getGeneratedKeys()) {
        if (!keys.next()) {
            throw new SQLException("Missing generated clan id");
        }
        clan.setDatabaseId(keys.getLong(1));
    }
}
```

- [ ] **Step 5: Executar testes focados**

Run:

```powershell
.\mvnw.cmd -Dtest=LeagueClanRefTest,LeaguePointsRequestTest,StorageManagerClanIdentityTest test
```

Expected: `BUILD SUCCESS`; o teste com mocks JDBC confirma que o ID retornado pelo banco é escrito no `Clan` e que ausência de generated key falha sem inventar identidade.

- [ ] **Step 6: Commit**

```powershell
git add src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/api src/main/java/net/sacredlabyrinth/phaed/simpleclans/Clan.java src/main/java/net/sacredlabyrinth/phaed/simpleclans/managers/StorageManager.java src/test/java/net/sacredlabyrinth/phaed/simpleclans/league/api src/test/java/net/sacredlabyrinth/phaed/simpleclans/managers/StorageManagerClanIdentityTest.java
git commit -m "feat(league): define stable clan point identity"
```

---

## Milestone 2 — Ledger global, idempotência e modo league-only

### Task 3: Separar o banco global e criar o schema definitivo

**Repository:** SimpleClans

**Files:**
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueDatabase.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueStorage.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/LeaguePointEntry.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueStanding.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/LeaguePeriod.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueOperation.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/managers/StorageManager.java`
- Modify: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueStorageSqlTest.java`
- Create: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueStorageSchemaTest.java`

**Interfaces:**

```java
final class LeagueDatabase implements AutoCloseable, LeagueStorage.Backend {
    Connection openConnection() throws SQLException;
    String getTableName(String logicalName);
    void createSchema();      // core only
    boolean validateSchema(); // node and core health check
}
```

O backend deve abrir uma conexão dedicada por operação/transaction. Não reutilizar a conexão local de `StorageManager` e não compartilhar um único `Connection` entre threads.

- [ ] **Step 1: Reescrever os testes de DDL para o schema aprovado**

Asserções obrigatórias:

```java
assertTrue(sql.contains("clan_group_id"));
assertTrue(sql.contains("clan_id"));
assertTrue(sql.contains("clan_group_name_snapshot"));
assertTrue(sql.contains("operation_key"));
assertTrue(sql.contains("UNIQUE KEY `uq_sc_league_period_operation` (`period_id`,`operation_key`)"));
assertFalse(sql.contains("league_reward_runs"));
assertFalse(sql.contains("rewards_executed"));
```

- [ ] **Step 2: Executar os testes e confirmar a falha**

Run:

```powershell
.\mvnw.cmd -Dtest=LeagueStorageSqlTest,LeagueStorageSchemaTest test
```

Expected: falhas porque o schema atual ainda usa tag e reward runs.

- [ ] **Step 3: Implementar `LeagueDatabase`**

Montar URL JDBC MySQL com as chaves de `sync.yml`, validar prefixo com `[A-Za-z0-9_]+`, fechar cada conexão via try-with-resources e distinguir erro de conexão de schema ausente. Não criar SQLite em produção; o backend SQLite permanece apenas em testes.

- [ ] **Step 4: Criar as duas tabelas globais vazias**

DDL essencial de pontos:

```sql
CREATE TABLE IF NOT EXISTS `sc_league_point_entries` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `period_id` BIGINT NOT NULL,
  `clan_group_id` VARCHAR(64) NOT NULL,
  `clan_id` BIGINT NOT NULL,
  `clan_group_name_snapshot` VARCHAR(100) NOT NULL,
  `clan_tag_snapshot` VARCHAR(25) NOT NULL,
  `clan_name_snapshot` VARCHAR(100) NOT NULL,
  `points_delta` INT NOT NULL,
  `reason` VARCHAR(255) NOT NULL,
  `operation` VARCHAR(16) NOT NULL,
  `created_at` DATETIME NOT NULL,
  `created_by` VARCHAR(64) NOT NULL,
  `server_name` VARCHAR(64) NOT NULL,
  `operation_key` VARCHAR(191) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_sc_league_period_operation` (`period_id`,`operation_key`),
  KEY `idx_sc_league_period_clan` (`period_id`,`clan_group_id`,`clan_id`)
);
```

Remover `rewards_executed` de períodos. Não criar foreign key que dificulte operação independente entre versões. Como o schema aprovado não possui coluna separada de scope, `operation` deve persistir direção e escopo solicitado em um valor estável (`ADD_MENSAL`, `ADD_TEMPORADA`, `ADD_AMBOS`, `REMOVE_MENSAL`, `REMOVE_TEMPORADA`, `REMOVE_AMBOS`). Assim um retry com scope divergente pode ser detectado sem ampliar o schema.

- [ ] **Step 5: Trocar leituras e modelos para identidade composta**

`LeaguePointEntry` e `LeagueStanding` carregam `LeagueClanRef` e `groupDisplayNameSnapshot`. Métodos `findPointEntries`, `sumPointsDelta`, histórico e auditoria recebem `groupId + clanId`, nunca tag.

- [ ] **Step 6: Remover a criação de tabelas da liga do `StorageManager` local**

Excluir as duas chamadas atuais a `new LeagueStorage(this).createTables()`. O schema global só é controlado pelo módulo da liga.

- [ ] **Step 7: Executar testes focados**

Run:

```powershell
.\mvnw.cmd -Dtest=LeagueStorageSqlTest,LeagueStorageSchemaTest test
```

Expected: `BUILD SUCCESS`.

- [ ] **Step 8: Commit**

```powershell
git add src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueDatabase.java src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueStorage.java src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/LeaguePointEntry.java src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueStanding.java src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/LeaguePeriod.java src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueOperation.java src/main/java/net/sacredlabyrinth/phaed/simpleclans/managers/StorageManager.java src/test/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueStorageSqlTest.java src/test/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueStorageSchemaTest.java
git commit -m "refactor(league): isolate global ledger storage"
```

### Task 4: Implementar a transação idempotente e o serviço assíncrono

**Repository:** SimpleClans

**Files:**
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/DefaultLeaguePointsService.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueStorage.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/managers/LeagueManager.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/proxy/ProxyManager.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/proxy/RedisManager.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/proxy/redis/RedisSyncMessage.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/proxy/redis/RedisSyncMessageType.java`
- Create: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueStorageIdempotencyTest.java`
- Create: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/league/DefaultLeaguePointsServiceTest.java`
- Create: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/proxy/RedisLeagueInvalidationTest.java`

**Interfaces:**

```java
public CompletionStage<LeaguePointsResult> submit(LeaguePointsRequest request) {
    return CompletableFuture.supplyAsync(() -> apply(request), executor);
}

LeaguePointsResult applyPointsTransaction(
        LeaguePointsRequest request,
        List<LeaguePeriod> periods,
        String canonicalGroupName,
        String serverId);
```

- [ ] **Step 1: Escrever testes de idempotência que falham**

Cobrir: primeira gravação `APPLIED`; retry idêntico `ALREADY_APPLIED`; mesmo `operationKey` com grupo, clã, delta, escopo, razão ou criador divergente `CONFLICT`; mensal + temporada atômico; duas chamadas concorrentes deixam uma linha por período; grupo desconhecido e grupo alheio em `node` retornam `REJECTED`.

- [ ] **Step 2: Executar os testes e confirmar a falha**

Run:

```powershell
.\mvnw.cmd -Dtest=LeagueStorageIdempotencyTest,DefaultLeaguePointsServiceTest test
```

Expected: falha porque o serviço e a restrição transacional ainda não existem.

- [ ] **Step 3: Implementar a comparação canônica de payload**

O payload idempotente compara, para todos os períodos resolvidos: `groupId`, `clanId`, snapshots, delta, scope solicitado codificado em `operation`, razão, criador e `operationKey`. `server_name` é auditoria da primeira aplicação e não deve transformar retry de outra instância no mesmo resultado lógico em conflito. `MENSAL` exige mensal ativo, `TEMPORADA` exige temporada ativa e `AMBOS` exige os dois; período exigido ausente retorna `REJECTED` antes de qualquer insert.

- [ ] **Step 4: Implementar uma única transação JDBC**

Fluxo obrigatório:

```java
connection.setAutoCommit(false);
try {
    List<LeaguePointEntry> existing = findByOperationKey(connection, periods, request.getOperationKey());
    if (!existing.isEmpty()) {
        LeaguePointsResult result = compareExisting(existing, request, periods);
        connection.rollback();
        return result;
    }
    List<LeaguePointEntry> inserted = insertForAllPeriods(connection, request, periods, canonicalGroupName, serverId);
    connection.commit();
    return LeaguePointsResult.applied(inserted);
} catch (SQLIntegrityConstraintViolationException duplicate) {
    connection.rollback();
    return rereadAndCompare(request, periods);
} catch (SQLException transientFailure) {
    connection.rollback();
    throw transientFailure;
} finally {
    connection.setAutoCommit(true);
}
```

Não confirmar subset de períodos. Se o retry encontrar subset impossível/inconsistente, retornar `CONFLICT`.

- [ ] **Step 5: Implementar validação por papel**

No `core`, aceitar qualquer `groupId` registrado. No `node`, exigir igualdade exata com `instance.group-id`. O `node` apenas encontra períodos existentes; o `core` pode garantir o mensal atual antes da transação.

- [ ] **Step 6: Publicar Redis somente após `commit()`**

Alterar a assinatura para:

```java
void sendLeaguePointsUpdate(String periodSlug, String groupId, long clanId);
```

Adicionar `clanGroupId` e `clanId` a `RedisSyncMessage`. Remover `LEAGUE_REWARD_RUN_CHANGED` e `sendLeagueRewardRunUpdate`.

- [ ] **Step 7: Mapear falhas sem vazar JDBC**

Validação e schema ausente retornam `REJECTED`; duplicidade divergente retorna `CONFLICT`; timeout/conexão indisponível retornam `TRANSIENT_FAILURE`. Erros de programação inesperados completam a future excepcionalmente e são logados.

- [ ] **Step 8: Executar testes focados**

Run:

```powershell
.\mvnw.cmd -Dtest=LeagueStorageIdempotencyTest,DefaultLeaguePointsServiceTest,RedisLeagueInvalidationTest test
```

Expected: `BUILD SUCCESS`; o teste Redis confirma `periodSlug + groupId + clanId` e ausência do evento de reward run.

- [ ] **Step 9: Commit**

```powershell
git add src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/DefaultLeaguePointsService.java src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueStorage.java src/main/java/net/sacredlabyrinth/phaed/simpleclans/managers/LeagueManager.java src/main/java/net/sacredlabyrinth/phaed/simpleclans/proxy src/test/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueStorageIdempotencyTest.java src/test/java/net/sacredlabyrinth/phaed/simpleclans/league/DefaultLeaguePointsServiceTest.java src/test/java/net/sacredlabyrinth/phaed/simpleclans/proxy/RedisLeagueInvalidationTest.java
git commit -m "feat(league): add idempotent async points service"
```

### Task 5: Inicializar o módulo da liga e o modo league-only

**Repository:** SimpleClans

**Files:**
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueModule.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/SimpleClans.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/commands/SCCommandManager.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/tasks/LeagueTask.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/proxy/RedisManager.java`
- Create: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueModuleTest.java`
- Create: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/commands/LeagueCommandRegistrationPolicyTest.java`

**Interfaces:**

```java
public final class LeagueModule implements AutoCloseable {
    boolean start();
    boolean isAvailable();
    LeagueRole getRole();
    LeagueManager getManager();
    LeaguePointsService getPointsService();
    LeagueGroupRegistry getGroupRegistry();
    void close();
}
```

- [ ] **Step 1: Escrever testes da matriz de inicialização que falham**

Cobrir:

| Papel/estado | Local clans | DDL global | lifecycle | API de pontos |
| --- | --- | --- | --- | --- |
| core saudável | não | sim | sim | disponível |
| core DB indisponível | não | tentativa | não | rejeita/degradada |
| node saudável | sim | não | não | disponível no próprio grupo |
| node schema ausente | sim | não | não | liga desabilitada |

No node, tanto schema ausente quanto MySQL global indisponível desabilitam somente `LeagueModule`; o runtime local completo continua ativo e registra um erro operacional claro.

- [ ] **Step 2: Executar os testes e confirmar a falha**

Run:

```powershell
.\mvnw.cmd -Dtest=LeagueModuleTest,LeagueCommandRegistrationPolicyTest test
```

Expected: falha porque `LeagueModule` e a política ainda não existem.

- [ ] **Step 3: Encapsular bootstrap e shutdown**

No `SimpleClans.onEnable()`:

```java
settingsManager = new SettingsManager(this);
syncSettingsManager = new SyncSettingsManager(this);
leagueModule = new LeagueModule(this);

if (leagueModule.getRole() == LeagueRole.CORE) {
    startLeagueOnlyRuntime();
    return;
}

startFullClanRuntime();
leagueModule.start();
```

`startLeagueOnlyRuntime()` pode carregar somente idioma, grupo canônico, banco global, manager/service, Redis da liga, menus da liga e comandos permitidos. Getters de componentes locais permanecem `null` no core e nenhum caminho permitido pode dereferenciá-los.

- [ ] **Step 4: Registrar serviços Bukkit**

Registrar `LeaguePointsService` e `LeagueGroupRegistry` no `ServicesManager` com o plugin como provider. Em `onDisable`, cancelar task, desregistrar serviços, parar executor e fechar banco antes de desligar Redis.

- [ ] **Step 5: Tornar o command manager consciente do papel**

Filtrar classes antes de instanciá-las:

```java
boolean shouldRegister(Class<? extends BaseCommand> type) {
    if (!plugin.isLeagueOnly()) {
        return !LeaguePeriodAdminCommands.class.equals(type) || plugin.getLeagueRole() == LeagueRole.CORE;
    }
    return LeagueCommands.class.equals(type) || LeaguePeriodAdminCommands.class.equals(type);
}
```

No core, registrar apenas dependências/contextos/completions usados pela liga; não construir resolvers que dependem de `ClanManager`. Remover `@Conditions("%basic_conditions")` das classes públicas da liga ou substituir por condição sem dependências locais.

- [ ] **Step 6: Restringir lifecycle ao core e movê-lo para execução assíncrona**

`LeagueTask.start()` só é chamado no core. O corpo usa o executor do módulo ou scheduler assíncrono e serializa operações de lifecycle com escritas do ledger.

- [ ] **Step 7: Proteger consumo Redis no core**

Quando `league-only`, ignorar eventos Redis normais de clã/jogador antes de acessar managers locais; aceitar somente invalidações da liga.

- [ ] **Step 8: Executar testes focados**

Run:

```powershell
.\mvnw.cmd -Dtest=LeagueModuleTest,LeagueCommandRegistrationPolicyTest test
```

Expected: `BUILD SUCCESS`.

- [ ] **Step 9: Commit**

```powershell
git add src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueModule.java src/main/java/net/sacredlabyrinth/phaed/simpleclans/SimpleClans.java src/main/java/net/sacredlabyrinth/phaed/simpleclans/commands/SCCommandManager.java src/main/java/net/sacredlabyrinth/phaed/simpleclans/tasks/LeagueTask.java src/main/java/net/sacredlabyrinth/phaed/simpleclans/proxy/RedisManager.java src/test/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueModuleTest.java src/test/java/net/sacredlabyrinth/phaed/simpleclans/commands/LeagueCommandRegistrationPolicyTest.java
git commit -m "feat(league): add league-only core runtime"
```

### Task 6: Separar comandos por papel e tornar a pontuação local assíncrona

**Repository:** SimpleClans

**Files:**
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/commands/staff/LeaguePeriodAdminCommands.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/commands/staff/LeaguePointsAdminCommands.java`
- Delete: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/commands/staff/LeagueAdminCommands.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/commands/SCCommandManager.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/commands/general/LeagueCommands.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/commands/completions/LeaguePeriodCompletion.java`
- Modify: chaves de comando/mensagem em todos os `src/main/resources/messages_*.properties` que já contêm traduções da liga.
- Create: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/commands/staff/LeaguePointsAdminCommandsTest.java`
- Create: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/commands/staff/LeaguePeriodAdminCommandsTest.java`

**Interfaces:**

```java
private LeaguePointsRequest request(Clan clan, int signedPoints, LeagueScope scope,
                                    String reason, CommandSender sender) {
    LeagueClanRef ref = new LeagueClanRef(
            syncSettings.getGroupId(),
            clan.getDatabaseId(),
            clan.getTag(),
            clan.getName());
    return new LeaguePointsRequest(ref, signedPoints, scope, reason, sender.getName(),
            "command:" + syncSettings.getServerId() + ":" + UUID.randomUUID());
}
```

- [ ] **Step 1: Escrever testes dos comandos que falham**

Cobrir registro por papel, clã local sem ponto anterior, `databaseId` obrigatório, chave `command:<serverId>:<uuid>`, retorno ao sender na thread principal e tradução de todos os status do serviço.

- [ ] **Step 2: Executar os testes e confirmar a falha**

Run:

```powershell
.\mvnw.cmd -Dtest=LeaguePointsAdminCommandsTest,LeaguePeriodAdminCommandsTest test
```

Expected: falha porque as classes ainda não foram separadas.

- [ ] **Step 3: Criar comandos de período exclusivos do core**

Mover `season create`, `season close`, auditoria global e reload para `LeaguePeriodAdminCommands`. Não aceitar `ClanInput` no core. Auditoria opcional por clã deve receber `groupId` e `clanId` explícitos ou somente período; nunca resolver tag em banco local.

- [ ] **Step 4: Criar comandos de pontos exclusivos do node**

Manter nomes `addpoints` e `removepoints`. O operador fornece apenas clã local, quantidade, escopo e razão; `groupId`, `clanId`, tag e nome são obtidos internamente. O callback de `CompletionStage` agenda a mensagem de Bukkit com `runTask`.

```java
pointsService.submit(request).whenComplete((result, error) ->
        Bukkit.getScheduler().runTask(plugin, () -> reply(sender, result, error)));
```

- [ ] **Step 5: Atualizar registro e help**

`LeaguePeriodAdminCommands` só no core; `LeaguePointsAdminCommands` só no node. Remover replacements e traduções de `rewards run/status`; manter `premios` apenas para visualização pública.

Alterar o histórico público compartilhado para não depender de `ClanInput`:

```java
public void history(CommandSender sender, @Name("group") String groupId,
                    @Name("clanId") long clanId,
                    @Optional @Name("period") String periodSlug);
```

Adicionar completion apenas para os IDs do `LeagueGroupRegistry`; `clanId` é obtido pelo clique no ranking ou informado explicitamente no chat.

- [ ] **Step 6: Executar testes focados**

Run:

```powershell
.\mvnw.cmd -Dtest=LeaguePointsAdminCommandsTest,LeaguePeriodAdminCommandsTest,LeagueCommandRegistrationPolicyTest test
```

Expected: `BUILD SUCCESS`.

- [ ] **Step 7: Commit**

```powershell
git add src/main/java/net/sacredlabyrinth/phaed/simpleclans/commands src/main/resources/messages_*.properties src/test/java/net/sacredlabyrinth/phaed/simpleclans/commands
git commit -m "refactor(league): split commands by server role"
```

### Task 7: Atualizar ranking, histórico, menus e remover execução de prêmios

**Repository:** SimpleClans

**Files:**
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueRankingCalculator.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/LeaguePointBalance.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueReward.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueRewardParser.java`
- Delete: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueRewardRunner.java`
- Delete: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueRewardRun.java`
- Delete: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueRewardRunStatus.java`
- Delete: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueRewardLogWriter.java`
- Delete: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueRewardTarget.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/managers/LeagueManager.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/ui/menus/MenuContext.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/ui/menus/MenuManager.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/ui/menus/MenuConditionEvaluator.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/ui/menus/MenuFrameRegistry.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/ui/menus/MenuLeaguePlaceholderSupplier.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/ui/menus/YamlMenuFrame.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/ui/frames/LeagueRankingFrame.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/ui/frames/LeagueClanDetailsFrame.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/ui/frames/LeagueHistoryFrame.java`
- Modify: `src/main/resources/menus/league-ranking.yml`
- Modify: `src/main/resources/menus/league-clan-details.yml`
- Modify: `src/main/resources/menus/league-history.yml`
- Modify: `src/main/resources/config.yml`
- Modify: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueRankingCalculatorTest.java`
- Modify: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/ui/menus/MenuDynamicLoreBuilderTest.java`
- Create: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/ui/menus/LeagueMenuIdentityTest.java`

**Interfaces:**

```java
public final class LeagueReward {
    private final int position;
    private final List<String> description;
}

// MenuContext
private String leagueClanGroupId;
private long leagueClanId;
```

- [ ] **Step 1: Escrever testes de identidade e snapshot que falham**

Cobrir mesma tag em grupos distintos, renome mantendo uma posição, tag reutilizada por outro `clanId`, snapshot mais recente por `created_at` e `id`, tie-break atual e cópia do contexto de menu com `groupId + clanId`.

- [ ] **Step 2: Executar os testes e confirmar a falha**

Run:

```powershell
.\mvnw.cmd -Dtest=LeagueRankingCalculatorTest,LeagueMenuIdentityTest,MenuDynamicLoreBuilderTest test
```

Expected: falhas porque ranking e menus ainda usam tag.

- [ ] **Step 3: Agrupar ranking pela identidade composta**

Usar `LeagueClanRef` como chave. Para exibição da standing, escolher os snapshots da última entrada ordenada por `created_at`, depois `id`; somar todas as entradas da mesma identidade. O último desempate determinístico deve usar `groupId`, depois `clanId`, não tag.

- [ ] **Step 4: Atualizar consultas públicas e menus**

Histórico/detalhes recebem `groupId + clanId`. Ranking e detalhes mostram `clanGroupNameSnapshot`; adicionar placeholders `{clan_group_id}` e `{clan_group_name}`. `MenuManager.createViewerContext`, `MenuConditionEvaluator` e `YamlMenuFrame` devem aceitar managers locais ausentes no core.

- [ ] **Step 5: Reduzir prêmios a descrição visual**

Remover target e commands de `LeagueReward`/parser e das posições configuradas em `config.yml`. Manter apenas `position` e `description`; remover `rewards_status` de `league-history.yml` e qualquer estado `rewardsExecuted` do manager/model/storage. Confirmar que fechar período apenas muda status.

- [ ] **Step 6: Confirmar remoção total da execução**

Run:

```powershell
rg -n "LeagueRewardRunner|LeagueRewardRun|reward-master|auto-rewards|rewards_executed|reward_runs|sendLeagueRewardRunUpdate" src/main src/test
```

Expected: nenhuma ocorrência. Ocorrências em documentação histórica fora de `src` são aceitáveis.

- [ ] **Step 7: Executar testes focados**

Run:

```powershell
.\mvnw.cmd -Dtest=LeagueRankingCalculatorTest,LeagueMenuIdentityTest,MenuDynamicLoreBuilderTest test
```

Expected: `BUILD SUCCESS`.

- [ ] **Step 8: Commit**

```powershell
git add -A src/main/java/net/sacredlabyrinth/phaed/simpleclans/league src/main/java/net/sacredlabyrinth/phaed/simpleclans/managers/LeagueManager.java src/main/java/net/sacredlabyrinth/phaed/simpleclans/ui src/main/resources/menus src/main/resources/config.yml src/test/java/net/sacredlabyrinth/phaed/simpleclans/league src/test/java/net/sacredlabyrinth/phaed/simpleclans/ui
git commit -m "feat(league): isolate rankings and keep rewards visual"
```

### Task 8: Fechar o milestone SimpleClans com testes de papel e API

**Repository:** SimpleClans

**Files:**
- Create: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueRoleIntegrationTest.java`
- Modify: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/league/DefaultLeaguePointsServiceTest.java`
- Modify: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/commands/LeagueCommandRegistrationPolicyTest.java`

**Interfaces:** Nenhuma API nova. Esta task valida em conjunto `LeagueModule`, `LeaguePointsService`, `LeagueGroupRegistry` e a política de registro de comandos já criados nas tasks anteriores.

- [ ] **Step 1: Criar teste de integração leve sem servidor Minecraft**

Com backends fake/SQLite de teste, validar `core` cria schema e aceita qualquer grupo, `node` não executa DDL, node rejeita outro grupo e clã sem ledger anterior recebe a primeira operação.

- [ ] **Step 2: Executar toda a suíte SimpleClans**

Run:

```powershell
.\mvnw.cmd test
```

Expected: `BUILD SUCCESS` e zero failures/errors.

- [ ] **Step 3: Instalar o snapshot para consumo do TitansBattle**

Run:

```powershell
.\mvnw.cmd -DskipTests install
```

Expected: `net.sacredlabyrinth.phaed.simpleclans:SimpleClans:2.19.3-SNAPSHOT` instalado no repositório Maven local.

- [ ] **Step 4: Verificar o diff**

Run:

```powershell
git diff --check
git status --short
```

Expected: nenhum erro de whitespace; somente alterações intencionais ainda não commitadas.

- [ ] **Step 5: Commit de ajustes de integração, se houver**

```powershell
git add src/test
git commit -m "test(league): cover core and node roles"
```

Se nenhum ajuste foi necessário após os commits anteriores, não criar commit vazio.

---

## Milestone 3 — Diretório remoto e identidade fixa no TitansBattle

### Task 9: Configurar fontes MySQL somente leitura e diretório remoto

**Repository:** TitansBattle

**Files:**
- Modify: `pom.xml`
- Create: `src/main/java/me/roinujnosde/titansbattle/league/RemoteClanSourceConfig.java`
- Create: `src/main/java/me/roinujnosde/titansbattle/league/RemoteClanDirectory.java`
- Create: `src/main/java/me/roinujnosde/titansbattle/league/RemoteClanDirectoryException.java`
- Modify: `src/main/java/me/roinujnosde/titansbattle/managers/ConfigManager.java`
- Modify: `src/main/resources/config.yml`
- Create: `src/test/java/me/roinujnosde/titansbattle/league/RemoteClanSourceConfigTest.java`
- Create: `src/test/java/me/roinujnosde/titansbattle/league/RemoteClanDirectoryTest.java`

**Interfaces:**

```java
public final class RemoteClanDirectory implements AutoCloseable {
    CompletionStage<List<LeagueClanRef>> findClans(UUID playerUuid);
    CompletionStage<Boolean> isStillMember(UUID playerUuid, LeagueClanRef selected);
    public void close();
}
```

- [ ] **Step 1: Inspecionar e preservar o diff preexistente**

Run:

```powershell
git -c safe.directory=C:/Users/tanz/Documents/develop/endercraft/2.forked/1.modified/TitansBattle-Ender diff -- pom.xml src/main/java/me/roinujnosde/titansbattle/managers/ConfigManager.java src/main/resources/config.yml
```

Expected: revisão explícita das mudanças do usuário antes de editar.

- [ ] **Step 2: Escrever testes que falham**

Cobrir parsing de duas fontes, prefixo inválido, resultados 0/1/N, mesma tag em fontes distintas e falha de uma fonte descartando todos os resultados.

- [ ] **Step 3: Executar e confirmar a falha**

Run:

```powershell
mvn.cmd -Dtest=RemoteClanSourceConfigTest,RemoteClanDirectoryTest test
```

Expected: falha de compilação pelos tipos ausentes.

- [ ] **Step 4: Atualizar dependências sem remover as já existentes**

Trocar a versão provided do SimpleClans para `2.19.3-SNAPSHOT`. Adicionar `com.zaxxer:HikariCP:5.1.0` e relocar `com.zaxxer.hikari` para `me.roinujnosde.titansbattle.shaded.hikari`. Adicionar `org.xerial:sqlite-jdbc:3.46.1.3` apenas em escopo de teste para testes JDBC. Preservar a dependência e o `depend` de EnderPlugin já presentes no working tree.

```xml
<dependency>
    <groupId>com.zaxxer</groupId>
    <artifactId>HikariCP</artifactId>
    <version>5.1.0</version>
</dependency>
<dependency>
    <groupId>org.xerial</groupId>
    <artifactId>sqlite-jdbc</artifactId>
    <version>3.46.1.3</version>
    <scope>test</scope>
</dependency>
```

- [ ] **Step 5: Implementar config e pools por origem**

Contrato:

```yaml
clan-sources:
  survival:
    mysql:
      host: localhost
      port: 3306
      database: simpleclans_survival
      username: titansbattle_reader
      password: ''
      table-prefix: sc_
```

Criar um `HikariDataSource` por `groupId`, com pool pequeno e credenciais somente leitura. Validar o `groupId` contra `LeagueGroupRegistry`; grupo sem nome canônico impede inicialização do modo remoto.

- [ ] **Step 6: Implementar consultas paralelas all-or-nothing**

Consulta por fonte:

```sql
SELECT c.id, c.tag, c.name
FROM `sc_players` p
JOIN `sc_clans` c ON c.tag = p.tag
WHERE p.uuid = ?
```

Confirmar os nomes reais das colunas no schema do SimpleClans antes de fixar o SQL. Usar `CompletableFuture.allOf`; qualquer exception completa a operação inteira excepcionalmente. Ordenar o resultado por nome canônico do grupo, tag e `clanId` para menu determinístico.

- [ ] **Step 7: Implementar revalidação em uma única fonte**

`isStillMember` consulta somente a pool de `selected.getGroupId()` e compara o `c.id`, não tag/nome.

- [ ] **Step 8: Executar testes focados**

Run:

```powershell
mvn.cmd -Dtest=RemoteClanSourceConfigTest,RemoteClanDirectoryTest test
```

Expected: `BUILD SUCCESS`.

- [ ] **Step 9: Commit cirúrgico**

```powershell
git add -p pom.xml src/main/java/me/roinujnosde/titansbattle/managers/ConfigManager.java src/main/resources/config.yml
git add src/main/java/me/roinujnosde/titansbattle/league/RemoteClanSourceConfig.java src/main/java/me/roinujnosde/titansbattle/league/RemoteClanDirectory.java src/main/java/me/roinujnosde/titansbattle/league/RemoteClanDirectoryException.java src/test/java/me/roinujnosde/titansbattle/league/RemoteClanSourceConfigTest.java src/test/java/me/roinujnosde/titansbattle/league/RemoteClanDirectoryTest.java
git commit -m "feat(league): add remote clan directory"
```

### Task 10: Implementar grupo remoto e seleção de clã no join

**Repository:** TitansBattle

**Files:**
- Create: `src/main/java/me/roinujnosde/titansbattle/types/RemoteClanGroup.java`
- Create: `src/main/java/me/roinujnosde/titansbattle/managers/RemoteClanGroupManager.java`
- Create: `src/main/java/me/roinujnosde/titansbattle/league/ClanSelectionService.java`
- Create: `src/main/java/me/roinujnosde/titansbattle/league/menu/ClanSelectionHolder.java`
- Create: `src/main/java/me/roinujnosde/titansbattle/listeners/ClanSelectionMenuListener.java`
- Modify: `src/main/java/me/roinujnosde/titansbattle/commands/TBCommands.java`
- Modify: `src/main/java/me/roinujnosde/titansbattle/TitansBattle.java`
- Modify: `src/main/resources/language-en.yml`
- Modify: `src/main/resources/language-pt_BR.yml`
- Create: `src/test/java/me/roinujnosde/titansbattle/types/RemoteClanGroupTest.java`
- Create: `src/test/java/me/roinujnosde/titansbattle/league/ClanSelectionServiceTest.java`

**Interfaces:**

```java
public final class RemoteClanGroup extends Group {
    private final LeagueClanRef clanRef;
    private final String groupDisplayName;
    private final Set<UUID> selectedMembers;

    @Override public String getId() {
        return clanRef.getGroupId() + ":" + clanRef.getClanId();
    }

    @Override public String getUniqueName() {
        return getId();
    }
}

public CompletionStage<SelectionResult> resolve(UUID playerUuid);
public CompletionStage<Boolean> revalidate(UUID playerUuid, LeagueClanRef selected);
```

- [ ] **Step 1: Inspecionar os diffs de join existentes**

Run:

```powershell
git -c safe.directory=C:/Users/tanz/Documents/develop/endercraft/2.forked/1.modified/TitansBattle-Ender diff -- src/main/java/me/roinujnosde/titansbattle/commands/TBCommands.java src/main/java/me/roinujnosde/titansbattle/TitansBattle.java src/main/resources/language-en.yml src/main/resources/language-pt_BR.yml
```

- [ ] **Step 2: Escrever testes 0/1/N que falham**

Casos: sem clã nega; um seleciona sem menu; vários exigem menu; clique revalida mesma identidade; lobby encerrado ou jogo trocado cancela; falha remota não usa parcial; slots do holder não aceitam item forjado.

- [ ] **Step 3: Executar e confirmar a falha**

Run:

```powershell
mvn.cmd -Dtest=RemoteClanGroupTest,ClanSelectionServiceTest test
```

Expected: falha de compilação.

- [ ] **Step 4: Implementar grupos internados pela identidade composta**

`RemoteClanGroupManager` mantém uma instância por `groupId:clanId`, obtém `GroupData` por esse mesmo ID composto e associa UUIDs somente após seleção validada. `getGroup(UUID)` serve compatibilidade fora do fluxo explícito, mas o gameplay do evento não pode depender dele. `getUniqueName()` retorna o ID composto para que tags iguais nunca colidam. `disband()` lança `UnsupportedOperationException`; `isLeaderOrOfficer()` retorna `false`, pois a fonte remota não fornece cargo.

- [ ] **Step 5: Implementar resolução após a elegibilidade existente**

Em `completeJoinAfterEligibilityLookup`, substituir chamada direta a `requestedGame.onJoin(...)` por `ClanSelectionService`. Toda consulta ocorre async; criação/abertura de inventário e chamada final de join retornam ao scheduler principal.

- [ ] **Step 6: Implementar menu com `InventoryHolder` próprio**

O holder guarda `Map<Integer, LeagueClanRef>` e a referência do jogo solicitado. Lore mostra nome, tag e nome canônico do grupo. Cancelar drag/click; aceitar somente slot presente no holder; fechar o inventário antes da revalidação.

- [ ] **Step 7: Revalidar e checar estado novamente**

Depois da consulta, checar player online, jogo atual idêntico, lobby ainda aceitando entrada e identidade ainda vinculada. Só então passar o `RemoteClanGroup` ao jogo.

- [ ] **Step 8: Executar testes focados**

Run:

```powershell
mvn.cmd -Dtest=RemoteClanGroupTest,ClanSelectionServiceTest,TBCommandsMessageTest test
```

Expected: `BUILD SUCCESS`.

- [ ] **Step 9: Commit cirúrgico**

```powershell
git add src/main/java/me/roinujnosde/titansbattle/types/RemoteClanGroup.java src/main/java/me/roinujnosde/titansbattle/managers/RemoteClanGroupManager.java src/main/java/me/roinujnosde/titansbattle/league/ClanSelectionService.java src/main/java/me/roinujnosde/titansbattle/league/menu/ClanSelectionHolder.java src/main/java/me/roinujnosde/titansbattle/listeners/ClanSelectionMenuListener.java src/test/java/me/roinujnosde/titansbattle/types/RemoteClanGroupTest.java src/test/java/me/roinujnosde/titansbattle/league/ClanSelectionServiceTest.java
git add -p src/main/java/me/roinujnosde/titansbattle/commands/TBCommands.java src/main/java/me/roinujnosde/titansbattle/TitansBattle.java src/main/resources/language-en.yml src/main/resources/language-pt_BR.yml src/test/java/me/roinujnosde/titansbattle/commands/TBCommandsMessageTest.java
git commit -m "feat(league): select remote clan on event join"
```

### Task 11: Passar o grupo selecionado explicitamente por todo o gameplay

**Repository:** TitansBattle

**Files:**
- Modify: `src/main/java/me/roinujnosde/titansbattle/events/PlayerJoinGameEvent.java`
- Modify: `src/main/java/me/roinujnosde/titansbattle/listeners/JoinGameListener.java`
- Modify: `src/main/java/me/roinujnosde/titansbattle/BaseGame.java`
- Modify: `src/main/java/me/roinujnosde/titansbattle/games/FreeForAllGame.java`
- Modify: `src/main/java/me/roinujnosde/titansbattle/games/EliminationTournamentGame.java`
- Modify: `src/main/java/me/roinujnosde/titansbattle/types/Warrior.java`
- Modify: `src/main/java/me/roinujnosde/titansbattle/hooks/papi/TBExpansion.java`
- Modify: `src/test/java/me/roinujnosde/titansbattle/events/PlayerJoinGameEventTest.java`
- Modify: `src/test/java/me/roinujnosde/titansbattle/listeners/JoinGameListenerTest.java`
- Create: `src/test/java/me/roinujnosde/titansbattle/BaseGameSelectedGroupTest.java`
- Modify: `src/test/java/me/roinujnosde/titansbattle/games/FreeForAllGameSpectatorRespawnTest.java`
- Modify: `src/test/java/me/roinujnosde/titansbattle/games/FreeForAllGameDeathmatchCageTest.java`
- Create: `src/test/java/me/roinujnosde/titansbattle/games/EliminationTournamentFixedGroupTest.java`
- Modify: `src/test/java/me/roinujnosde/titansbattle/hooks/papi/TBExpansionPlaceholderTest.java`

**Interfaces:**

```java
public void onJoin(@NotNull Warrior warrior, @Nullable Group selectedGroup);
protected boolean canJoin(@NotNull Warrior warrior, @Nullable Group selectedGroup, boolean lateJoin);
public @Nullable Group getAssignedGroup(@NotNull Warrior warrior);

public PlayerJoinGameEvent(Warrior warrior, Player player, BaseGame game,
                           Group selectedGroup, boolean lateJoin);
public @Nullable Group getSelectedGroup();
```

- [ ] **Step 1: Inspecionar os diffs preexistentes de gameplay**

Run:

```powershell
git -c safe.directory=C:/Users/tanz/Documents/develop/endercraft/2.forked/1.modified/TitansBattle-Ender diff -- src/main/java/me/roinujnosde/titansbattle/BaseGame.java src/main/java/me/roinujnosde/titansbattle/games/FreeForAllGame.java src/main/java/me/roinujnosde/titansbattle/games/EliminationTournamentGame.java src/main/java/me/roinujnosde/titansbattle/hooks/papi/TBExpansion.java
```

Expected: identificar e preservar os ajustes de cage, pontos e placeholders já presentes.

- [ ] **Step 2: Escrever testes que mudam o vínculo dinâmico após o join**

Selecionar grupo A, fazer o `GroupManager` passar a responder grupo B e confirmar que limite de grupos, sons, kills/deaths, eliminações, late join/readd, placeholders e pontos continuam usando A.

- [ ] **Step 3: Executar e confirmar a falha**

Run:

```powershell
mvn.cmd -Dtest=PlayerJoinGameEventTest,JoinGameListenerTest,BaseGameSelectedGroupTest test
```

Expected: falhas porque listeners e `BaseGame` ainda chamam `Warrior.getGroup()`.

- [ ] **Step 4: Fixar o grupo antes de validar e entrar**

`canJoin` cria o evento com `selectedGroup`; `JoinGameListener` usa somente `event.getSelectedGroup()`. Após validação, teleport e demais condições, `onJoin` grava `groups.put(warrior, selectedGroup)` uma vez. Manter `onJoin(Warrior)` como adaptador legado que resolve dinamicamente uma única vez e delega ao overload.

- [ ] **Step 5: Corrigir todas as resoluções internas do evento**

Substituir chamadas dinâmicas nos caminhos de evento apontados por:

```powershell
rg -n "warrior\.getGroup\(|groupManager\.getGroup\(" src/main/java/me/roinujnosde/titansbattle/BaseGame.java src/main/java/me/roinujnosde/titansbattle/games src/main/java/me/roinujnosde/titansbattle/listeners/JoinGameListener.java src/main/java/me/roinujnosde/titansbattle/hooks/papi/TBExpansion.java
```

Cada ocorrência deve ser classificada: gameplay de evento usa `getAssignedGroup`; fluxos legados fora do evento podem continuar dinâmicos.

- [ ] **Step 6: Tornar estatísticas de Warrior explícitas**

Adicionar overloads:

```java
public void increaseKills(String game, @Nullable Group assignedGroup);
public void increaseDeaths(String game, @Nullable Group assignedGroup);
```

O overload antigo delega com `getGroup()` para compatibilidade. `BaseGame.onDeath` usa o grupo fixado para atualizar `GroupData`.

- [ ] **Step 7: Preservar identidade em late join e readd**

Adicionar `addLateParticipant(Warrior, Group)` e passar seleção validada. Readd de casualty reutiliza o valor já guardado em `groups`; nunca repõe com `warrior.getGroup()`.

Ao sair no lobby, cancelar ou encerrar o evento, liberar a associação do UUID em `RemoteClanGroupManager` somente depois que o mapa fixo do evento não precisar mais dela. Isso evita membership remoto residual entre execuções.

- [ ] **Step 8: Atualizar placeholders**

Quando houver jogo ativo, `TBExpansion` obtém o grupo por `BaseGame.getAssignedGroup`. Fora de jogo, mantém comportamento legado. Atualizar testes já modificados do PAPI sem remover suas coberturas atuais.

- [ ] **Step 9: Executar testes focados**

Run:

```powershell
mvn.cmd -Dtest=PlayerJoinGameEventTest,JoinGameListenerTest,BaseGameSelectedGroupTest,FreeForAllGameSpectatorRespawnTest,FreeForAllGameDeathmatchCageTest,EliminationTournamentFixedGroupTest,TBExpansionPlaceholderTest test
```

Expected: `BUILD SUCCESS`.

- [ ] **Step 10: Commit cirúrgico**

```powershell
git add src/main/java/me/roinujnosde/titansbattle/events/PlayerJoinGameEvent.java src/main/java/me/roinujnosde/titansbattle/listeners/JoinGameListener.java src/main/java/me/roinujnosde/titansbattle/types/Warrior.java src/test/java/me/roinujnosde/titansbattle/events/PlayerJoinGameEventTest.java src/test/java/me/roinujnosde/titansbattle/listeners/JoinGameListenerTest.java src/test/java/me/roinujnosde/titansbattle/BaseGameSelectedGroupTest.java
git add -p src/main/java/me/roinujnosde/titansbattle/BaseGame.java src/main/java/me/roinujnosde/titansbattle/games/FreeForAllGame.java src/main/java/me/roinujnosde/titansbattle/games/EliminationTournamentGame.java src/main/java/me/roinujnosde/titansbattle/hooks/papi/TBExpansion.java src/test/java/me/roinujnosde/titansbattle/games/FreeForAllGameSpectatorRespawnTest.java src/test/java/me/roinujnosde/titansbattle/games/FreeForAllGameDeathmatchCageTest.java src/test/java/me/roinujnosde/titansbattle/games/EliminationTournamentFixedGroupTest.java src/test/java/me/roinujnosde/titansbattle/hooks/papi/TBExpansionPlaceholderTest.java
git commit -m "fix(league): keep selected clan fixed during events"
```

### Task 12: Atualizar o bloqueio de 72 horas para ser isolado por origem

**Repository:** TitansBattle

**Files:**
- Modify: `src/main/java/me/roinujnosde/titansbattle/managers/ClanLockManager.java`
- Create: `src/main/java/me/roinujnosde/titansbattle/managers/ClanLockDecision.java`
- Create: `src/main/java/me/roinujnosde/titansbattle/managers/ClanLockStorageException.java`
- Modify: `src/main/java/me/roinujnosde/titansbattle/managers/DatabaseManager.java`
- Modify: `src/main/java/me/roinujnosde/titansbattle/BaseGame.java`
- Modify: `src/main/java/me/roinujnosde/titansbattle/commands/TBCommands.java`
- Create/Modify: `src/test/java/me/roinujnosde/titansbattle/managers/ClanLockManagerTest.java`

**Interfaces:**

```java
ClanLockDecision evaluate(UUID playerUuid, String groupId, long clanId);
void recordParticipation(UUID playerUuid, String groupId, long clanId)
        throws ClanLockStorageException;
void clearHistory(UUID playerUuid) throws ClanLockStorageException;

enum ClanLockStatus {
    ALLOWED,
    BLOCKED,
    UNAVAILABLE
}
```

- [ ] **Step 1: Inspecionar o teste preexistente não rastreado**

Run:

```powershell
Get-Content -Raw src/test/java/me/roinujnosde/titansbattle/managers/ClanLockManagerTest.java
```

Expected: preservar intenções úteis do teste do usuário e ampliá-lo, não substituí-lo cegamente.

- [ ] **Step 2: Escrever casos por origem que falham**

Cobrir: mesmo clã no mesmo grupo permitido; outro `clanId` no mesmo `groupId` bloqueado; clã em outro grupo permitido; arredondamento de horas; expirado liberado; erro JDBC retorna `UNAVAILABLE`; registro só após join bem-sucedido.

- [ ] **Step 3: Executar e confirmar a falha**

Run:

```powershell
mvn.cmd -Dtest=ClanLockManagerTest,BaseGameSelectedGroupTest test
```

Expected: falha porque tabela e métodos atuais usam um `String clan_id` global.

- [ ] **Step 4: Criar a tabela vazia com nova identidade**

Usar DDL compatível com MySQL e SQLite:

```sql
CREATE TABLE IF NOT EXISTS tb_clan_history (
  player_uuid VARCHAR(36) NOT NULL,
  group_id VARCHAR(64) NOT NULL,
  clan_id BIGINT NOT NULL,
  participated_at BIGINT NOT NULL
);
```

No MySQL, incluir `KEY idx_tb_clan_history_player_group_time (player_uuid, group_id, participated_at)` dentro do `CREATE TABLE`. No SQLite, executar `CREATE INDEX IF NOT EXISTS idx_tb_clan_history_player_group_time ON tb_clan_history (player_uuid, group_id, participated_at)`. Como não há migração, remover referências às colunas antigas `uuid`, `timestamp` e `clan_id VARCHAR`.

- [ ] **Step 5: Consultar somente a origem selecionada**

```sql
SELECT clan_id, participated_at
FROM tb_clan_history
WHERE player_uuid = ? AND group_id = ? AND participated_at > ?
ORDER BY participated_at DESC
LIMIT 1;
```

Se o último `clanId` do grupo for igual ao selecionado, permitir; se diferente e ainda dentro de 72 horas, bloquear. Erro JDBC não equivale a histórico vazio: retornar `UNAVAILABLE` e negar a entrada com mensagem de indisponibilidade, preservando o bloqueio em modo fail-closed.

- [ ] **Step 6: Mover o registro para depois da entrada confirmada**

`canJoin` apenas consulta. `onJoin` chama `recordParticipation` depois que todas as validações, teleport e inclusão em `participants/groups` tiveram sucesso. Usar o `LeagueClanRef` contido em `RemoteClanGroup`, não fazer parsing de tag. Se a persistência falhar, desfazer a inclusão em `participants/groups`, devolver o jogador ao destino de saída e informar indisponibilidade; não deixar uma participação bem-sucedida sem lock persistido.

- [ ] **Step 7: Manter o comando de limpeza existente**

`clearclanhistory` apaga todos os grupos do jogador, como hoje. Atualizar mensagens de bloqueio para mostrar grupo canônico, tag snapshot e horas restantes sem expor somente um ID opaco.

- [ ] **Step 8: Executar testes focados**

Run:

```powershell
mvn.cmd -Dtest=ClanLockManagerTest,BaseGameSelectedGroupTest,TBCommandsMessageTest test
```

Expected: `BUILD SUCCESS`.

- [ ] **Step 9: Commit cirúrgico**

```powershell
git add src/main/java/me/roinujnosde/titansbattle/managers/ClanLockManager.java src/main/java/me/roinujnosde/titansbattle/managers/ClanLockDecision.java src/main/java/me/roinujnosde/titansbattle/managers/ClanLockStorageException.java src/main/java/me/roinujnosde/titansbattle/managers/DatabaseManager.java src/test/java/me/roinujnosde/titansbattle/managers/ClanLockManagerTest.java
git add -p src/main/java/me/roinujnosde/titansbattle/BaseGame.java src/main/java/me/roinujnosde/titansbattle/commands/TBCommands.java src/test/java/me/roinujnosde/titansbattle/BaseGameSelectedGroupTest.java src/test/java/me/roinujnosde/titansbattle/commands/TBCommandsMessageTest.java
git commit -m "fix(league): scope clan lock by origin"
```

---

## Milestone 4 — Outbox durável e entrega pela API

### Task 13: Agrupar pontos por identidade e persistir a outbox antes do envio

**Repository:** TitansBattle

**Files:**
- Create: `src/main/java/me/roinujnosde/titansbattle/league/LeaguePointsAccumulator.java`
- Create: `src/main/java/me/roinujnosde/titansbattle/league/LeaguePointsEntry.java`
- Create: `src/main/java/me/roinujnosde/titansbattle/league/outbox/LeagueOutboxEntry.java`
- Create: `src/main/java/me/roinujnosde/titansbattle/league/outbox/LeagueOutboxStatus.java`
- Create: `src/main/java/me/roinujnosde/titansbattle/league/outbox/LeagueOutboxStorage.java`
- Modify: `src/main/java/me/roinujnosde/titansbattle/managers/DatabaseManager.java`
- Modify: `src/main/java/me/roinujnosde/titansbattle/BaseGame.java`
- Modify: `src/test/java/me/roinujnosde/titansbattle/LeaguePointsAccumulatorTest.java`
- Create: `src/test/java/me/roinujnosde/titansbattle/league/outbox/LeagueOutboxStorageTest.java`

**Interfaces:**

```java
public final class LeaguePointsAccumulator {
    void add(LeagueClanRef clan, int points, String shortReason, String detail);
    List<LeaguePointsEntry> entries();
    void clear();
}

public final class LeagueOutboxStorage {
    void setup();
    void enqueueEvent(UUID eventRunId, List<LeaguePointsEntry> entries,
                      LeagueScope scope, String eventName);
    Optional<LeagueOutboxEntry> findNextPending(long now);
    void reschedule(long id, int attempts, long nextAttemptAt, String error);
    void markFailed(long id, int attempts, String error);
    void delete(long id);
}
```

- [ ] **Step 1: Inspecionar e preservar o teste/acumulador atual**

Run:

```powershell
Get-Content -Raw src/test/java/me/roinujnosde/titansbattle/LeaguePointsAccumulatorTest.java
git -c safe.directory=C:/Users/tanz/Documents/develop/endercraft/2.forked/1.modified/TitansBattle-Ender diff -- src/main/java/me/roinujnosde/titansbattle/BaseGame.java
```

- [ ] **Step 2: Escrever testes que falham**

Cobrir: mesma tag em grupos diferentes gera duas entradas; renome no mesmo `groupId + clanId` agrega; `eventRunId` estável durante a execução; duas finalizações criam uma linha por clã; restart encontra `PENDING`; nenhum envio é iniciado se persistência falha.

- [ ] **Step 3: Executar e confirmar a falha**

Run:

```powershell
mvn.cmd -Dtest=LeaguePointsAccumulatorTest,LeagueOutboxStorageTest test
```

Expected: falha porque acumulador ainda usa nome e não existe outbox.

- [ ] **Step 4: Extrair o acumulador e chaveá-lo por `LeagueClanRef`**

`addLeaguePoints(Group, ...)` exige `RemoteClanGroup` em modo remoto e extrai o ref. Para modo de grupo legado sem ref, apenas manter logs/estatísticas antigas; não fabricar `groupId` nem enviar à liga global.

- [ ] **Step 5: Gerar um `eventRunId` por execução**

Gerar UUID quando uma nova execução entra no lobby, preservar até `finish/cancel`, e limpar somente depois que `enqueueEvent` confirmar a transação local. Reentradas de `finish` usam o mesmo UUID.

- [ ] **Step 6: Criar a tabela local vazia**

```sql
CREATE TABLE IF NOT EXISTS tb_league_point_outbox (
  id BIGINT PRIMARY KEY,
  event_run_id VARCHAR(36) NOT NULL,
  operation_key VARCHAR(191) NOT NULL UNIQUE,
  group_id VARCHAR(64) NOT NULL,
  clan_id BIGINT NOT NULL,
  clan_tag_snapshot VARCHAR(25) NOT NULL,
  clan_name_snapshot VARCHAR(100) NOT NULL,
  points INT NOT NULL,
  scope VARCHAR(16) NOT NULL,
  reason VARCHAR(255) NOT NULL,
  status VARCHAR(16) NOT NULL,
  attempts INT NOT NULL,
  next_attempt_at BIGINT NOT NULL,
  last_error TEXT NULL,
  created_at BIGINT NOT NULL
);
```

Adaptar o `id` para `AUTO_INCREMENT` no MySQL e `INTEGER PRIMARY KEY AUTOINCREMENT` no SQLite. Criar índice `(status, next_attempt_at, id)`.

- [ ] **Step 7: Expor conexões independentes no banco local**

Adicionar a `DatabaseManager` um factory que abre nova conexão MySQL/SQLite com a configuração existente. `LeagueOutboxStorage` abre/fecha sua própria conexão por operação e não compartilha o `Connection` usado por saves assíncronos de warriors/groups.

- [ ] **Step 8: Persistir todas as operações em uma transação local**

Para cada entrada:

```text
operationKey = titans:<eventRunId>:<groupId>:<clanId>
```

Usar insert idempotente: duplicate da mesma operation key é tratado como já enfileirado; payload divergente lança erro e preserva a outbox existente. Limpar acumulador somente após commit local.

- [ ] **Step 9: Substituir o dispatch de comando**

Remover `dispatchCommand("clanleague addevent ...")`. `flushLeaguePoints` apenas escreve log e chama `enqueueEvent`; o worker da próxima task será o único emissor.

- [ ] **Step 10: Executar testes focados**

Run:

```powershell
mvn.cmd -Dtest=LeaguePointsAccumulatorTest,LeagueOutboxStorageTest test
```

Expected: `BUILD SUCCESS`.

- [ ] **Step 11: Commit cirúrgico**

```powershell
git add src/main/java/me/roinujnosde/titansbattle/league/LeaguePointsAccumulator.java src/main/java/me/roinujnosde/titansbattle/league/LeaguePointsEntry.java src/main/java/me/roinujnosde/titansbattle/league/outbox src/test/java/me/roinujnosde/titansbattle/league/outbox/LeagueOutboxStorageTest.java
git add -p src/main/java/me/roinujnosde/titansbattle/managers/DatabaseManager.java src/main/java/me/roinujnosde/titansbattle/BaseGame.java src/test/java/me/roinujnosde/titansbattle/LeaguePointsAccumulatorTest.java
git commit -m "feat(league): persist event points in durable outbox"
```

### Task 14: Entregar a outbox pelo LeaguePointsService com retry indefinido

**Repository:** TitansBattle

**Files:**
- Create: `src/main/java/me/roinujnosde/titansbattle/league/LeaguePointsClient.java`
- Create: `src/main/java/me/roinujnosde/titansbattle/league/outbox/LeagueOutboxBackoff.java`
- Create: `src/main/java/me/roinujnosde/titansbattle/league/outbox/LeagueOutboxWorker.java`
- Modify: `src/main/java/me/roinujnosde/titansbattle/TitansBattle.java`
- Modify: `src/main/resources/plugin.yml`
- Create: `src/test/java/me/roinujnosde/titansbattle/league/outbox/LeagueOutboxBackoffTest.java`
- Create: `src/test/java/me/roinujnosde/titansbattle/league/outbox/LeagueOutboxWorkerTest.java`

**Interfaces:**

```java
public final class LeaguePointsClient {
    CompletionStage<LeaguePointsResult> submit(LeagueOutboxEntry entry);
    LeagueGroupRegistry requireGroupRegistry();
}

public final class LeagueOutboxWorker implements AutoCloseable {
    void start();
    void runOnce();
    void close();
}
```

- [ ] **Step 1: Escrever testes do worker que falham**

Cobrir `APPLIED` e `ALREADY_APPLIED` removendo linha; `CONFLICT` e `REJECTED` marcando `FAILED`; `TRANSIENT_FAILURE`, timeout, serviço ausente e future excepcional reagendando; restart retomando pendente; apenas um item em voo; `close()` impedindo novo polling.

- [ ] **Step 2: Escrever teste puro do backoff**

Valores esperados em segundos: tentativa 1 = 5, 2 = 10, 3 = 20, 4 = 40, e teto de 300 em todas as tentativas posteriores.

- [ ] **Step 3: Executar e confirmar a falha**

Run:

```powershell
mvn.cmd -Dtest=LeagueOutboxBackoffTest,LeagueOutboxWorkerTest test
```

Expected: falha de compilação.

- [ ] **Step 4: Resolver as APIs pelo Bukkit ServicesManager**

Não fazer cast de `SimpleClans` nem acessar `ClanManager`. Obter `LeaguePointsService` e `LeagueGroupRegistry` por `getRegistration`. Ausência temporária do serviço é falha transitória; ausência do `groupId` no registry torna a entrega `FAILED` via resultado `REJECTED`.

- [ ] **Step 5: Construir a solicitação exatamente a partir da outbox**

```java
new LeaguePointsRequest(
    new LeagueClanRef(entry.getGroupId(), entry.getClanId(),
        entry.getClanTagSnapshot(), entry.getClanNameSnapshot()),
    entry.getPoints(),
    entry.getScope(),
    entry.getReason(),
    "titansbattle",
    entry.getOperationKey());
```

- [ ] **Step 6: Implementar um único worker assíncrono**

Usar `ScheduledExecutorService` de uma thread. `runOnce` lê a primeira linha vencida, envia e só agenda o próximo poll após finalizar o resultado atual. Aplicar timeout finito à future para que o worker não fique preso; timeout é transitório.

Não criar estado `PROCESSING`: a linha permanece `PENDING` durante o envio. Se o processo cair depois do commit global e antes de `delete`, o próximo start reenviará a mesma operation key e concluirá com `ALREADY_APPLIED`.

```java
switch (result.getStatus()) {
    case APPLIED:
    case ALREADY_APPLIED:
        storage.delete(entry.getId());
        break;
    case CONFLICT:
    case REJECTED:
        storage.markFailed(entry.getId(), attempts, result.getMessageKey());
        logPermanentFailure(entry, result.getMessageKey());
        break;
    case TRANSIENT_FAILURE:
        reschedule(entry, result.getMessageKey());
        break;
}
```

- [ ] **Step 7: Implementar logs operacionais**

Todo `FAILED` registra ID da outbox, operation key, `groupId`, `clanId`, motivo e a frase de que o tratamento é por SQL manual. Não imprimir senhas/configuração JDBC.

- [ ] **Step 8: Integrar lifecycle do plugin**

Iniciar o worker depois de `DatabaseManager.setup()` e da verificação das APIs. No disable: parar worker, fechar pools do diretório e só então fechar o banco local. Mesclar `softdepend: [SimpleClans]` ao `plugin.yml`, preservando o hard depend existente de EnderPlugin.

- [ ] **Step 9: Executar testes focados**

Run:

```powershell
mvn.cmd -Dtest=LeagueOutboxBackoffTest,LeagueOutboxWorkerTest,LeagueOutboxStorageTest test
```

Expected: `BUILD SUCCESS`.

- [ ] **Step 10: Commit cirúrgico**

```powershell
git add src/main/java/me/roinujnosde/titansbattle/league/LeaguePointsClient.java src/main/java/me/roinujnosde/titansbattle/league/outbox/LeagueOutboxBackoff.java src/main/java/me/roinujnosde/titansbattle/league/outbox/LeagueOutboxWorker.java src/test/java/me/roinujnosde/titansbattle/league/outbox/LeagueOutboxBackoffTest.java src/test/java/me/roinujnosde/titansbattle/league/outbox/LeagueOutboxWorkerTest.java
git add -p src/main/java/me/roinujnosde/titansbattle/TitansBattle.java src/main/resources/plugin.yml
git commit -m "feat(league): deliver outbox with durable retries"
```

### Task 15: Fechar a integração do TitansBattle e os modos de grupo

**Repository:** TitansBattle

**Files:**
- Modify: `src/main/java/me/roinujnosde/titansbattle/TitansBattle.java`
- Modify: `src/main/java/me/roinujnosde/titansbattle/managers/RemoteClanGroupManager.java`
- Modify: `src/main/java/me/roinujnosde/titansbattle/commands/TBCommands.java`
- Modify: `src/main/java/me/roinujnosde/titansbattle/hooks/papi/TBExpansion.java`
- Modify: `src/main/resources/config.yml`
- Modify: `src/main/resources/language-en.yml`
- Modify: `src/main/resources/language-pt_BR.yml`
- Modify: `src/main/resources/plugin.yml`
- Create: `src/test/java/me/roinujnosde/titansbattle/league/RemoteLeagueBootstrapTest.java`

**Interfaces:** Nenhuma API pública nova. O bootstrap conecta os contratos existentes `RemoteClanDirectory`, `RemoteClanGroupManager`, `ClanSelectionService`, `LeagueOutboxStorage` e `LeagueOutboxWorker`.

- [ ] **Step 1: Escrever teste da seleção de GroupManager que falha**

Quando `clan-sources` existe e os serviços da liga estão presentes, usar `RemoteClanGroupManager`; sem fontes, preservar integração legada existente. Configuração remota incompleta deve desabilitar entrada em modo remoto com erro explícito, nunca cair silenciosamente para clãs locais no core.

- [ ] **Step 2: Executar e confirmar a falha**

Run:

```powershell
mvn.cmd -Dtest=RemoteLeagueBootstrapTest test
```

Expected: falha porque o bootstrap ainda instancia `SimpleClansGroupManager` diretamente.

- [ ] **Step 3: Centralizar bootstrap remoto**

Ordem de enable:

1. carregar config/idioma;
2. iniciar banco local e tabelas de lock/outbox;
3. resolver `LeagueGroupRegistry` e `LeaguePointsService`;
4. abrir pools do diretório;
5. instalar `RemoteClanGroupManager`;
6. registrar menu/listeners;
7. iniciar worker da outbox.

Falha dos itens 3–5 impede apenas entradas de eventos em modo remoto; a outbox já persistida continua `PENDING` e tenta novamente quando o serviço voltar.

- [ ] **Step 4: Revisar todos os caminhos de entrada**

Aplicar seleção remota também ao late join administrativo. Challenge/fluxos que não passam pelo join de evento permanecem legados e não podem atribuir pontos à liga global sem `LeagueClanRef` explícito.

- [ ] **Step 5: Finalizar mensagens e configuração**

Adicionar mensagens em inglês e português para: consulta em andamento, nenhum clã, fonte indisponível, escolha cancelada, vínculo alterado, grupo desconhecido, lock por origem e serviço temporariamente indisponível. Textos públicos em português devem usar acentuação correta.

- [ ] **Step 6: Executar a suíte completa do TitansBattle**

Run:

```powershell
mvn.cmd test
```

Expected: `BUILD SUCCESS` e zero failures/errors.

- [ ] **Step 7: Verificar referências dinâmicas e comando legado de pontos**

Run:

```powershell
rg -n "clanleague addevent|SimpleClansGroupManager|warrior\.getGroup\(|groupManager\.getGroup\(" src/main/java/me/roinujnosde/titansbattle
```

Expected: nenhum dispatch de pontuação por comando; `SimpleClansGroupManager` apenas no fallback legado; resoluções dinâmicas restantes documentadamente fora do gameplay remoto.

- [ ] **Step 8: Commit cirúrgico**

```powershell
git add src/test/java/me/roinujnosde/titansbattle/league/RemoteLeagueBootstrapTest.java
git add -p src/main/java/me/roinujnosde/titansbattle/TitansBattle.java src/main/java/me/roinujnosde/titansbattle/managers/RemoteClanGroupManager.java src/main/java/me/roinujnosde/titansbattle/commands/TBCommands.java src/main/java/me/roinujnosde/titansbattle/hooks/papi/TBExpansion.java src/main/resources/config.yml src/main/resources/language-en.yml src/main/resources/language-pt_BR.yml src/main/resources/plugin.yml src/test/java
git commit -m "feat(league): complete remote league runtime"
```

---

## Milestone 5 — Validação cruzada e operação

### Task 16: Validar os dois plugins e o fluxo de falha/recuperação

**Repositories:** SimpleClans e TitansBattle

**Files:**
- Nenhuma alteração de produção é planejada nesta task. Se uma validação falhar, registrar antes uma task corretiva curta com os caminhos exatos e então aplicar TDD sobre essa falha.

**Interfaces:** Nenhuma. A validação exercita os contratos públicos já definidos nos dois plugins e não deve criar uma nova camada de integração.

- [ ] **Step 1: Validar SimpleClans do zero**

Run no SimpleClans:

```powershell
.\mvnw.cmd clean test
.\mvnw.cmd -DskipTests install
```

Expected: ambos `BUILD SUCCESS`.

- [ ] **Step 2: Validar TitansBattle contra o snapshot instalado**

Run no TitansBattle:

```powershell
mvn.cmd clean test
```

Expected: `BUILD SUCCESS`.

- [ ] **Step 3: Executar checks estáticos nos dois repositórios**

Run em cada repo:

```powershell
git diff --check
git status --short
```

No SimpleClans, confirmar também:

```powershell
rg -n "LeagueRewardRunner|LeagueRewardRun|reward-master|auto-rewards|rewards_executed|league_reward_runs" src/main src/test
```

Expected: nenhuma referência à execução de prêmios e nenhum erro de whitespace.

- [ ] **Step 4: Preparar três configurações temporárias de teste manual**

- SimpleClans core: `league.role: core`, sem banco local de clãs, grupos `survival` e `oneblock`.
- SimpleClans node: `league.role: node`, `instance.group-id: survival`, banco local survival e banco global.
- TitansBattle central: duas `clan-sources`, banco local próprio e SimpleClans core carregado.

Não commitar credenciais reais. Usar usuários MySQL com privilégios mínimos: core DDL/DML em `sc_league_*`, node DML sem DDL, TitansBattle somente `SELECT` nas fontes.

- [ ] **Step 5: Executar matriz manual de identidade**

Com um UUID presente em `survival:ALPHA` e `oneblock:ALPHA`:

1. entrar e confirmar menu com duas origens;
2. escolher survival e concluir evento;
3. confirmar operação outbox `titans:<eventRunId>:survival:<clanId>`;
4. confirmar linhas mensal/temporada e ranking survival;
5. entrar por oneblock dentro de 72 horas e confirmar permissão;
6. trocar para outro clã survival e confirmar bloqueio;
7. renomear tag/nome do clã, pontuar novamente e confirmar a mesma standing;
8. recriar a tag com outro `clanId` e confirmar standing separada.

- [ ] **Step 6: Executar matriz manual de resiliência**

1. interromper MySQL global antes do fim do evento;
2. confirmar outbox `PENDING` e retry crescente até 300 segundos;
3. reiniciar TitansBattle e confirmar retomada;
4. restaurar MySQL e confirmar remoção após `APPLIED`;
5. simular commit global seguido de perda de resposta e confirmar `ALREADY_APPLIED` sem duplicata;
6. alterar manualmente payload com operation key existente e confirmar `FAILED` + log com instrução de SQL;
7. derrubar uma clan source durante o join e confirmar que nenhum resultado parcial é apresentado.

- [ ] **Step 7: Confirmar papéis e permissões operacionais**

- Core: sem `StorageManager`/`ClanManager`; cria schema/períodos; não registra `addpoints/removepoints`.
- Node: clãs locais funcionais; não executa DDL/lifecycle; comandos pontuam somente seu groupId.
- TitansBattle: não grava banco de origem nem tabelas globais diretamente.
- Prêmios: apenas descrições nos menus, sem comando de execução ou estado de entrega.

- [ ] **Step 8: Revisar commits e working trees**

Run no SimpleClans:

```powershell
git log --oneline -12
git status --short
```

Run no TitansBattle:

```powershell
git -c safe.directory=C:/Users/tanz/Documents/develop/endercraft/2.forked/1.modified/TitansBattle-Ender log --oneline -12
git -c safe.directory=C:/Users/tanz/Documents/develop/endercraft/2.forked/1.modified/TitansBattle-Ender status --short
```

Expected: commits pequenos por task; alterações preexistentes do usuário que não pertencem ao plano continuam preservadas e fora dos commits da liga.

- [ ] **Step 9: Commit somente correções encontradas na validação**

Usar `git add -p` e uma mensagem que descreva a correção concreta. Não criar commit genérico nem incluir credenciais, bancos, jars ou arquivos de servidor.

---

## Completion Criteria

- [ ] Todos os testes Maven dos dois projetos passam a partir de `clean`.
- [ ] O core inicia sem armazenamento ou managers locais de clã.
- [ ] O node preserva o SimpleClans completo e só pontua seu próprio grupo.
- [ ] `LeaguePointsService` é assíncrono, transacional e idempotente por período + operation key.
- [ ] Ranking, histórico, menus, Redis e eventos usam `groupId + clanId`.
- [ ] O TitansBattle consulta todas as origens em paralelo e aplica semântica all-or-nothing.
- [ ] A seleção remota é revalidada e permanece fixa durante todo o evento.
- [ ] O bloqueio de 72 horas é independente por `groupId` e persiste no banco do TitansBattle.
- [ ] A outbox é persistida antes do envio, retoma após restart e tenta falhas transitórias indefinidamente.
- [ ] Falhas permanentes ficam `FAILED` com log suficiente para SQL manual.
- [ ] Não existe execução automática/manual de prêmios nem `sc_league_reward_runs`.
- [ ] Nenhuma mudança local preexistente do TitansBattle foi perdida ou incluída indevidamente.
