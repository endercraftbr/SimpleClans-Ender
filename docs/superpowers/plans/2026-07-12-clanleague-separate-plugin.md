# ClanLeague Separate Plugin Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Entregar o plugin `ClanLeague` (jar próprio) com liga global MySQL + Redis de invalidação, e fazer o SimpleClans dos nodes consumir a API só para menus/exibição.

**Architecture:** SimpleClans permanece na raiz (paths iguais ao upstream). `clanleague/` é projeto Maven irmão com jar próprio. ClanLeague é dono do schema/períodos no `core` e aceita pontos por API/comando; nodes escrevem só o próprio `groupId`. SimpleClans soft-depende da API, expõe `databaseId` do clã e renderiza menus. Sem TitansBattle, outbox ou `league-only`.

**Tech Stack:** Java 8 (`--release 8`), Spigot/Paper API, ACF, JDBC/MySQL, Jedis, JUnit 5, Mockito, Maven (SC na raiz + ClanLeague irmão) + shade.

## Global Constraints

- Spec: `docs/superpowers/specs/2026-07-12-clanleague-separate-plugin-design.md` é a fonte de verdade.
- **Não mover** `src/` nem substituir o `pom.xml` da raiz por um parent que force relocação — layout compatível com merges do upstream.
- ClanLeague **não** depende de SimpleClans em compile time.
- SimpleClans depende de ClanLeague com `provided` (API no classpath do server via jar do plugin).
- Pacote do novo plugin: `net.endercraft.clanleague` (API em `...api`).
- Sem records/sealed; API Java 8.
- Nenhum JDBC/Redis bloqueante na thread principal do Bukkit.
- Sem execução de prêmios, outbox, HTTP remoto, modo `league-only`.
- Prefixo de tabelas configurável (default `cl_`); tabelas `league_periods` e `league_point_entries`.
- Cada task termina com testes focados verdes + commit pequeno.
- Referência de domínio (não copiar acoplamentos): `SimpleClans_old` em `../SimpleClans_old/src/main/java/.../league/`.

---

## File Structure Map

```
/
  pom.xml                          # SimpleClans (paths iguais ao upstream; + dep provided ClanLeague)
  src/                             # SimpleClans — NÃO mover
    main/java/...                  # + databaseId, ClanLeagueHook, menus/placeholders
    main/resources/...
  clanleague/
    pom.xml                        # Maven próprio (versão alinhada à do SC)
    src/main/java/net/endercraft/clanleague/
      ClanLeaguePlugin.java
      LeagueRole.java
      config/LeagueSettings.java
      api/
        LeagueClanRef.java
        LeagueScope.java
        LeaguePointsStatus.java
        LeaguePointsRequest.java
        LeaguePointsResult.java
        LeaguePointsService.java
        LeagueQueryService.java
        LeagueGroupRegistry.java
        LeaguePeriodView.java
        LeagueStandingView.java
        LeagueHistoryEntryView.java
      storage/
        LeagueDatabase.java
        LeagueStorage.java
      domain/
        LeaguePeriod.java
        LeaguePeriodType.java
        LeaguePeriodStatus.java
        LeaguePointEntry.java
        LeagueStanding.java
        LeaguePeriodCalculator.java
        LeagueRankingCalculator.java
      service/
        DefaultLeaguePointsService.java
        DefaultLeagueQueryService.java
        ConfiguredLeagueGroupRegistry.java
        LeagueManager.java
      redis/
        LeagueRedisBus.java
      commands/
        LeagueAdminCommands.java
        LeaguePointsCommands.java
    src/main/resources/
      plugin.yml
      config.yml
      messages.properties
    src/test/java/...
```

---

## Milestone 1 — Scaffold ClanLeague irmão + contratos API

### Task 1: Criar módulo `clanleague` sem mover o SimpleClans

**Files:**
- Create: `clanleague/pom.xml`
- Create: `clanleague/src/main/java/net/endercraft/clanleague/ClanLeaguePlugin.java` (stub onEnable/onDisable)
- Create: `clanleague/src/main/resources/plugin.yml`
- Modify: `pom.xml` (raiz) — adicionar depois dependency `ClanLeague` com `provided` (pode ficar comentada/skip até o artefato existir; nesta task só garantir que `mvn -f clanleague/pom.xml package` funciona)
- Modify: `.github/workflows/*.yml` — build ClanLeague antes/além do SimpleClans, sem alterar paths de `src/`

**Interfaces:**
- Produz: `clanleague/target/ClanLeague.jar`; SimpleClans continua buildando na raiz com `mvn package`

- [ ] **Step 1: Criar `clanleague/pom.xml` mínimo (projeto independente)**

```xml
<groupId>net.endercraft.clanleague</groupId>
<artifactId>ClanLeague</artifactId>
<version>2.19.3-SNAPSHOT</version> <!-- alinhar à versão do SimpleClans na raiz -->
<!-- spigot-api provided, jedis, acf-paper, junit, mockito; compiler release 8; shade jedis/acf -->
<!-- finalName ClanLeague -->
```

Não usar `<parent>` apontando para o POM do SimpleClans (esse POM é o artefato SC). Se quiser compartilhar versões depois, extrair um BOM opcional — fora do MVP.

`plugin.yml` stub:

```yaml
name: ClanLeague
main: net.endercraft.clanleague.ClanLeaguePlugin
version: '${project.version}'
api-version: '1.13'
```

Stub:

```java
package net.endercraft.clanleague;

import org.bukkit.plugin.java.JavaPlugin;

public final class ClanLeaguePlugin extends JavaPlugin {
    @Override
    public void onEnable() {
        getLogger().info("ClanLeague stub enabled");
    }
}
```

- [ ] **Step 2: Compilar ClanLeague e SimpleClans (raiz intacta)**

```bash
mvn -f clanleague/pom.xml -q -DskipTests package
mvn -q -DskipTests package
```

Expected: `BUILD SUCCESS`; jars em `clanleague/target/` e `target/` (SimpleClans). Confirmar que `src/` não foi movido (`git status` sem rename em massa de fontes SC).

- [ ] **Step 3: Ajustar CI para os dois builds**

Ex.: step `mvn -f clanleague/pom.xml package` seguido de `mvn package`, ou `install` do ClanLeague no `.m2` local antes do SC quando a dep `provided` for adicionada (Task 11).

- [ ] **Step 4: Commit**

```bash
git add clanleague .github/workflows
git commit -m "build: add ClanLeague sibling module without moving SimpleClans sources"
```

---

### Task 2: Tipos e interfaces da API pública

**Files:**
- Create: `clanleague/src/main/java/net/endercraft/clanleague/api/*.java` (lista no File Structure Map)
- Create: `clanleague/src/main/java/net/endercraft/clanleague/LeagueRole.java`
- Test: `clanleague/src/test/java/net/endercraft/clanleague/api/LeagueClanRefTest.java`
- Test: `clanleague/src/test/java/net/endercraft/clanleague/api/LeaguePointsRequestTest.java`

**Interfaces:**

```java
public enum LeagueRole { CORE, NODE;
  public static LeagueRole fromConfig(String raw) {
    return "core".equalsIgnoreCase(raw) ? CORE : NODE;
  }
}

public final class LeagueClanRef {
  public LeagueClanRef(String groupId, long clanId, String clanTagSnapshot, String clanNameSnapshot);
  public String getGroupId();
  public long getClanId();
  public String getClanTagSnapshot();
  public String getClanNameSnapshot();
  // equals/hashCode: groupId + clanId only
}

public enum LeagueScope { MONTHLY, SEASON, BOTH; }
public enum LeaguePointsStatus { APPLIED, ALREADY_APPLIED, CONFLICT, REJECTED, TRANSIENT_FAILURE; }

public final class LeaguePointsRequest {
  public LeaguePointsRequest(LeagueClanRef clan, int pointsDelta, LeagueScope scope,
      String reason, String createdBy, String operationKey);
  // getters; reject pointsDelta==0; trim strings
}

public final class LeaguePointsResult {
  public static LeaguePointsResult applied(List<?> entries);
  public static LeaguePointsResult alreadyApplied(List<?> entries);
  public static LeaguePointsResult conflict(String messageKey);
  public static LeaguePointsResult rejected(String messageKey);
  public static LeaguePointsResult transientFailure(String messageKey);
  public LeaguePointsStatus getStatus();
  public List<?> getEntries(); // concrete entry type in domain; API can use LeaguePointEntryView later — keep List<LeaguePointEntry> in same module api package or domain package public
  public String getMessageKey();
}

public interface LeaguePointsService {
  CompletionStage<LeaguePointsResult> submit(LeaguePointsRequest request);
}

public interface LeagueGroupRegistry {
  Optional<String> findDisplayName(String groupId);
  Map<String, String> getGroups();
}

public interface LeagueQueryService {
  Optional<LeaguePeriodView> getCurrentMonthly();
  Optional<LeaguePeriodView> getActiveSeason();
  List<LeagueStandingView> getRanking(String periodSlug, int limit);
  List<LeagueHistoryEntryView> getHistory(String groupId, long clanId, String periodSlug, int limit);
  Optional<LeagueStandingView> getStanding(String groupId, long clanId, String periodSlug);
}
```

Views (`LeaguePeriodView`, `LeagueStandingView`, `LeagueHistoryEntryView`) são DTOs imutáveis Java 8 no pacote `api` (slug, displayName, status, points, position, snapshots, etc.).

- [ ] **Step 1: Escrever testes que falham**

```java
@Test
void equalsIgnoresSnapshots() {
  LeagueClanRef a = new LeagueClanRef("survival", 10L, "abc", "A");
  LeagueClanRef b = new LeagueClanRef("survival", 10L, "xyz", "Z");
  assertEquals(a, b);
}

@Test
void rejectsZeroPoints() {
  assertThrows(IllegalArgumentException.class, () ->
    new LeaguePointsRequest(new LeagueClanRef("survival", 1L, "t", "n"),
      0, LeagueScope.MONTHLY, "r", "admin", "k1"));
}
```

- [ ] **Step 2: Rodar testes**

```bash
mvn -pl clanleague -Dtest=LeagueClanRefTest,LeaguePointsRequestTest test
```

Expected: FAIL (classes missing).

- [ ] **Step 3: Implementar classes/interfaces mínimas**

- [ ] **Step 4: Rodar testes — PASS**

- [ ] **Step 5: Commit**

```bash
git commit -m "feat(clanleague): add public API types and service interfaces"
```

---

### Task 3: Config (`role`, MySQL, Redis, grupos, timezone)

**Files:**
- Create: `clanleague/src/main/resources/config.yml`
- Create: `clanleague/src/main/java/net/endercraft/clanleague/config/LeagueSettings.java`
- Create: `clanleague/src/main/java/net/endercraft/clanleague/service/ConfiguredLeagueGroupRegistry.java`
- Test: `clanleague/src/test/java/net/endercraft/clanleague/config/LeagueSettingsTest.java`
- Test: `clanleague/src/test/java/net/endercraft/clanleague/service/ConfiguredLeagueGroupRegistryTest.java`

**Interfaces:**
- Produz: `LeagueSettings` com getters tipados; `ConfiguredLeagueGroupRegistry implements LeagueGroupRegistry`

`config.yml`:

```yaml
role: node
server-id: survival-01
group-id: survival
time-zone: America/Sao_Paulo
monthly-display-name-format: 'Mensal {year}-{month}'

mysql:
  host: localhost
  port: 3306
  database: clanleague
  username: clanleague
  password: ''
  table-prefix: 'cl_'

redis:
  enabled: true
  host: localhost
  port: 6379
  password: ''
  database: 0
  channel: clanleague:invalidate

groups:
  survival:
    display-name: Survival
  oneblock:
    display-name: OneBlock
```

Regras de validação em `LeagueSettings.load(FileConfiguration)`:
- `role=node` exige `group-id` não vazio
- `role=core` pode omitir `group-id`
- MySQL host/database/username obrigatórios
- Grupos: mapa `id → display-name` trimado; ids case-sensitive como na config

- [ ] **Step 1: Testes de validação (node sem group-id falha; registry resolve display name)**

- [ ] **Step 2: Implementar load + registry**

- [ ] **Step 3: `mvn -pl clanleague -Dtest=LeagueSettingsTest,ConfiguredLeagueGroupRegistryTest test` → PASS**

- [ ] **Step 4: Commit**

```bash
git commit -m "feat(clanleague): add config loader and group registry"
```

---

## Milestone 2 — Storage, períodos e pontuação

### Task 4: Schema MySQL + `LeagueStorage` (períodos e ledger)

**Files:**
- Create: `clanleague/src/main/java/net/endercraft/clanleague/storage/LeagueDatabase.java`
- Create: `clanleague/src/main/java/net/endercraft/clanleague/storage/LeagueStorage.java`
- Create: domain types `LeaguePeriod`, `LeaguePeriodType`, `LeaguePeriodStatus`, `LeaguePointEntry`
- Test: `clanleague/src/test/java/net/endercraft/clanleague/storage/LeagueStorageSchemaTest.java`
- Test: `clanleague/src/test/java/net/endercraft/clanleague/storage/LeagueStorageSqlTest.java` (H2 MySQL-mode **ou** backend in-memory fake; preferir fake `Backend` injetável como na old)

**Interfaces:**

```java
public final class LeagueStorage {
  public void createTables();           // core only caller
  public boolean schemaReady();         // node validation: both tables exist
  public LeaguePeriod findPeriodBySlug(String slug);
  public LeaguePeriod insertPeriod(LeaguePeriod period);
  public void updatePeriodStatus(LeaguePeriod period);
  public LeaguePeriod findActiveSeason();
  public LeaguePointsResult applyPoints(LeaguePointsRequest request, String groupDisplayName,
      List<LeaguePeriod> targetPeriods, String serverName) throws SQLException;
  public List<LeagueStanding> loadStandings(long periodId);
  public List<LeaguePointEntry> loadHistory(long periodId, String groupId, long clanId, int limit);
}
```

DDL (MySQL), nomes com prefixo:

```sql
CREATE TABLE IF NOT EXISTS `cl_league_periods` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `type` VARCHAR(16) NOT NULL,
  `slug` VARCHAR(64) NOT NULL,
  `display_name` VARCHAR(128) NOT NULL,
  `starts_at` DATETIME NOT NULL,
  `ends_at` DATETIME NOT NULL,
  `status` VARCHAR(16) NOT NULL,
  `closed_at` DATETIME NULL,
  `closed_by` VARCHAR(64) NULL,
  `created_at` DATETIME NOT NULL,
  `created_by` VARCHAR(64) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_slug` (`slug`)
);

CREATE TABLE IF NOT EXISTS `cl_league_point_entries` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `period_id` BIGINT NOT NULL,
  `clan_group_id` VARCHAR(64) NOT NULL,
  `clan_id` BIGINT NOT NULL,
  `clan_group_name_snapshot` VARCHAR(128) NOT NULL,
  `clan_tag_snapshot` VARCHAR(32) NOT NULL,
  `clan_name_snapshot` VARCHAR(128) NOT NULL,
  `points_delta` INT NOT NULL,
  `reason` VARCHAR(255) NOT NULL,
  `operation` VARCHAR(16) NOT NULL,
  `created_at` DATETIME NOT NULL,
  `created_by` VARCHAR(64) NOT NULL,
  `server_name` VARCHAR(64) NOT NULL,
  `operation_key` VARCHAR(191) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_period_op` (`period_id`, `operation_key`),
  KEY `idx_rank` (`period_id`, `clan_group_id`, `clan_id`)
);
```

Idempotência em `applyPoints`:
1. Abrir transação
2. Para cada período alvo, tentar INSERT
3. Se unique violation: SELECT existente; se payload equivalente → `ALREADY_APPLIED`; senão `CONFLICT` e rollback
4. Commit → `APPLIED`

- [ ] **Step 1: Teste de schema SQL gerado contém colunas `clan_group_id` e `operation_key`**

- [ ] **Step 2: Teste fake backend — apply duas vezes mesma key → ALREADY_APPLIED; key reusada com delta diferente → CONFLICT**

- [ ] **Step 3: Implementar storage**

- [ ] **Step 4: Testes PASS**

- [ ] **Step 5: Commit**

```bash
git commit -m "feat(clanleague): add MySQL storage for periods and point ledger"
```

---

### Task 5: Calculadoras de período e ranking + `LeagueManager`

**Files:**
- Create: `LeaguePeriodCalculator.java`, `LeagueRankingCalculator.java`, `LeagueManager.java`, `LeagueStanding.java`
- Test: `LeaguePeriodCalculatorTest`, `LeagueRankingCalculatorTest`, `LeagueManagerPeriodTest`

**Interfaces:**

```java
public final class LeaguePeriodCalculator {
  public LeaguePeriodCalculator(ZoneId zone, Clock clock);
  public LeaguePeriod currentMonthlyPeriod(String displayNameFormat, String createdBy);
}

public final class LeagueRankingCalculator {
  public List<LeagueStanding> rank(List<LeaguePointEntry> entries);
  // order: higher points; earlier time to final total; groupId+clanId deterministic
}

public final class LeagueManager {
  public LeaguePeriod ensureCurrentMonthlyPeriod(); // CORE only; NODE throws or no-op + log
  public LeaguePeriod createSeason(String slug, LocalDateTime start, LocalDateTime end,
      String displayName, String createdBy) throws LeagueException;
  public void closePeriod(String slug, String closedBy) throws LeagueException;
  public LeaguePeriod promoteScheduledSeasons(); // ACTIVE if now in range; close expired
}
```

Regras temporada (spec): sem overlap; só uma ACTIVE recebendo pontos.

- [ ] **Step 1: Testes unitários de monthly slug `monthly-2026-07` na zona `America/Sao_Paulo`**

- [ ] **Step 2: Teste ranking — empate de pontos, quem chegou ao total antes vence**

- [ ] **Step 3: Implementar**

- [ ] **Step 4: PASS + commit**

```bash
git commit -m "feat(clanleague): add period lifecycle and ranking calculators"
```

---

### Task 6: `DefaultLeaguePointsService` + `DefaultLeagueQueryService`

**Files:**
- Create: `service/DefaultLeaguePointsService.java`, `service/DefaultLeagueQueryService.java`
- Test: `DefaultLeaguePointsServiceTest.java`, `DefaultLeagueQueryServiceTest.java`

**Interfaces:**
- Consome: `LeagueStorage`, `LeagueGroupRegistry`, `LeagueRole`, `ExecutorService`, optional `Consumer` pós-commit para Redis
- Produz: implementações registráveis em Bukkit Services

Fluxo `submit`:
1. Se storage/manager indisponível → `rejected("league.unavailable")`
2. Registry sem group → `rejected("league.group.unknown")`
3. NODE e `request.clan.groupId != settings.groupId` → `rejected("league.group.forbidden")`
4. Resolver períodos por scope (monthly current + active season); NODE não chama `ensureCurrentMonthlyPeriod` — se mensal ausente → `rejected`/`transientFailure`
5. CORE pode `ensureCurrentMonthlyPeriod` antes de gravar
6. `CompletableFuture.supplyAsync` no executor; nunca na thread chamadora se for main
7. Após `APPLIED`/`ALREADY_APPLIED` com sucesso de commit, callback invalidação

- [ ] **Step 1: Testes — node rejeita outro groupId; core aceita; BOTH grava 2 períodos na mesma chamada (mock storage)**

- [ ] **Step 2: Implementar**

- [ ] **Step 3: PASS + commit**

```bash
git commit -m "feat(clanleague): implement points and query services"
```

---

## Milestone 3 — Plugin bootstrap, Redis, comandos

### Task 7: Redis invalidation bus

**Files:**
- Create: `redis/LeagueRedisBus.java`
- Test: `LeagueRedisBusTest.java` (codec/parse; mock Jedis se necessário — testar serialização da mensagem)

**Interfaces:**

```java
public final class LeagueRedisBus implements AutoCloseable {
  public void start(Consumer<LeagueInvalidateEvent> onEvent);
  public void publishPoints(String periodSlug, String groupId, long clanId);
  public void publishPeriod(String periodSlug);
  public void close();
}

public final class LeagueInvalidateEvent {
  public enum Kind { POINTS, PERIOD }
  // kind, periodSlug, groupId nullable, clanId nullable
}
```

Payload compacto JSON ou `kind|period|group|clanId`. Falha de publish só loga warning — não falha a pontuação já commitada.

- [ ] **Step 1: Teste round-trip encode/decode**

- [ ] **Step 2: Implementar com Jedis pub/sub em thread daemon**

- [ ] **Step 3: PASS + commit**

```bash
git commit -m "feat(clanleague): add Redis cache invalidation bus"
```

---

### Task 8: `ClanLeaguePlugin` lifecycle

**Files:**
- Create: `ClanLeaguePlugin.java`
- Modify: `plugin.yml` (commands/permissions)
- Test: `ClanLeaguePluginLifecycleTest.java` (role CORE chama createTables; NODE com schema missing → available=false)

**Interfaces:**
- Produz: plugin que registra Services; `isAvailable()`; fecha executor/redis/db no disable

Bootstrap:
1. Load `config.yml`
2. Open `LeagueDatabase`
3. Se CORE → `createTables()` + `ensureCurrentMonthlyPeriod` + task periódica de promoção/fechamento (a cada 1–5 min)
4. Se NODE → `schemaReady()`; se false, log severo e não registrar services
5. Registrar `LeaguePointsService`, `LeagueQueryService`, `LeagueGroupRegistry` com `ServicePriority.Normal`
6. Start Redis se enabled
7. Wire invalidação: services limpam cache local simples (`ConcurrentHashMap` de rankings) no evento Redis

- [ ] **Step 1: Teste unitário do branching CORE vs NODE com storage fake**

- [ ] **Step 2: Implementar plugin**

- [ ] **Step 3: PASS + commit**

```bash
git commit -m "feat(clanleague): wire plugin lifecycle for core and node roles"
```

---

### Task 9: Comandos admin ACF

**Files:**
- Create: `commands/LeagueAdminCommands.java` (season create/close; só CORE)
- Create: `commands/LeaguePointsCommands.java` (addpoints/removepoints)
- Create: `messages.properties`
- Modify: `plugin.yml` permissions `clanleague.admin.*`
- Test: `LeaguePointsCommandsTest.java`, `LeagueAdminCommandsTest.java` (política de registro por role)

**Comandos (raiz `/clanleague` ou `/clleague`):**

```text
/clanleague season create <slug> <start> <end> <displayName...>
/clanleague season close <slug>
/clanleague addpoints <groupId> <clanId> <tag> <name> <points> <scope> <reason...>
/clanleague removepoints <groupId> <clanId> <tag> <name> <points> <scope> <reason...>
```

- CORE: season + points (qualquer group cadastrado)
- NODE: só points; `groupId` deve igualar config (ou comando omite groupId e usa o da config)
- `operationKey`: `command:<serverId>:<uuid>`
- Resposta assíncrona: agendar mensagem na main thread após `CompletionStage`

- [ ] **Step 1: Testes de política — season commands não registram em NODE**

- [ ] **Step 2: Implementar + i18n mínima PT/EN nas properties**

- [ ] **Step 3: PASS + commit**

```bash
git commit -m "feat(clanleague): add admin season and points commands"
```

---

## Milestone 4 — Integração SimpleClans (databaseId + menus)

### Task 10: Expor `databaseId` no `Clan` e carregar/salvar no StorageManager

**Files:**
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/Clan.java` — campo `long databaseId`, getters/setters
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/managers/StorageManager.java` — ler `id` em `retrieveClans`/`retrieveOneClan`; após INSERT capturar generated key
- Test: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/ClanDatabaseIdTest.java` (se houver harness SQL; senão teste unitário set/get + verificar que retrieve seta id via mock ResultSet se existir padrão no projeto)

**Interfaces:**
- Produz: `clan.getDatabaseId()` > 0 após load do MySQL

INSERT atual não lê generated keys — alterar para `Statement.RETURN_GENERATED_KEYS` e `clan.setDatabaseId(...)`.

- [ ] **Step 1: Teste — Clan persiste databaseId**

- [ ] **Step 2: Implementar load/insert**

- [ ] **Step 3: PASS + commit**

```bash
git commit -m "feat(simpleclans): load and expose clan database id"
```

---

### Task 11: Soft-depend ClanLeague + bridge de serviços

**Files:**
- Modify: `pom.xml` (raiz) — dependency `net.endercraft.clanleague:ClanLeague` `provided` (CI: `mvn -f clanleague/pom.xml install` antes)
- Modify: `src/main/resources/plugin.yml` — softdepend `ClanLeague`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/ClanLeagueHook.java` (resolve services; null-safe)
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/SimpleClans.java` — init hook after enable
- Create: config opcional `instance.group-id` em `sync.yml` **somente para montar refs nos menus/comandos de conveniência** (ou ler do ClanLeague via settings service — preferir perguntar ao `LeagueGroupRegistry` + config local)

Adicionar em `sync.yml` do SimpleClans:

```yaml
instance:
  group-id: survival   # used when building LeagueClanRef for local clan
```

`ClanLeagueHook`:

```java
public final class ClanLeagueHook {
  public boolean isAvailable();
  public LeagueQueryService queries();
  public LeaguePointsService points();
  public LeagueGroupRegistry groups();
  public String localGroupId();
}
```

Comando de conveniência no SC (opcional mas útil no node):

```text
/clan league addpoints <tag> <points> <scope> <reason...>
```

Monta `LeagueClanRef(localGroupId, clan.getDatabaseId(), tag, name)` e chama API. Só se hook available e `databaseId > 0`.

- [ ] **Step 1: Teste — hook returns unavailable when service missing**

- [ ] **Step 2: Implementar**

- [ ] **Step 3: PASS + commit**

```bash
git commit -m "feat(simpleclans): soft-depend ClanLeague and service hook"
```

---

### Task 12: Menus da liga (ranking, histórico, detalhes)

**Files:**
- Create: `src/main/resources/menus/league-ranking.yml`
- Create: `src/main/resources/menus/league-history.yml`
- Create: `src/main/resources/menus/league-clan-details.yml`
- Modify: `src/main/resources/menus/main.yml` — entradas mensal/temporada/histórico com `conditions` de liga disponível
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/ui/menus/MenuLeaguePlaceholderSupplier.java`
- Create/Modify: frames ou `YamlMenuFrame` actions `league-ranking-monthly` etc. (seguir padrão YAML já usado no Ender)
- Modify: `src/main/resources/messages.properties` / `messages_pt_BR.properties` — permissões `simpleclans.anyone.league`
- Test: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/ui/menus/MenuLeaguePlaceholderSupplierTest.java`

**Placeholders mínimos:** `{league_monthly_period_name}`, `{league_season_period_name}`, `{clan_group_name}`, `{position}`, `{points}`, `{clan_tag}`, `{clan_name}`

Quando hook indisponível: item `unavailable` ou condition `clanleague_available` falsa.

Cache local no supplier: invalidar via listener que ClanLeague não precisa conhecer — polling curto **ou** SC também assina o mesmo canal Redis (YAGNI: TTL 10s no cache do supplier basta se Redis falhar; ainda assim conectar ao mesmo channel se `sync.redis` já existe). Preferência spec: invalidação Redis — se SC já tem `RedisManager`, publicar/consumir evento compatível **ou** o supplier escuta só TTL. **Decisão do plano:** cache TTL 5–10s no SC + tentar subscribe no channel `clanleague:invalidate` reusando config Redis do `sync.yml` se enabled; se Redis off, só TTL.

- [ ] **Step 1: Teste placeholders com query service mock**

- [ ] **Step 2: YAML + supplier + main menu entries (copiar estrutura visual da old, sem rewards runner)**

- [ ] **Step 3: PASS + commit**

```bash
git commit -m "feat(simpleclans): add league menus backed by ClanLeague API"
```

---

## Milestone 5 — Fechamento

### Task 13: Verificação de ponta a ponta e critérios da spec

**Files:**
- Create: `clanleague/src/test/java/.../LeagueEndToEndTest.java` (storage fake: core ensure monthly → submit BOTH → query ranking → segunda submit same key → ALREADY_APPLIED)
- Modify: README curto em `clanleague/README.md` (deploy core vs node)

Checklist manual (documentar no README):
1. Core sozinho sobe e cria schema
2. Node sem schema: liga indisponível, SC clãs ok
3. Tags iguais em groupIds diferentes não somam
4. Menus no node; core sem SC

- [ ] **Step 1: Escrever E2E teste in-memory**

- [ ] **Step 2: Rodar testes dos dois projetos**

```bash
mvn -f clanleague/pom.xml test
mvn test
```

Expected: PASS em ambos.

- [ ] **Step 3: Commit**

```bash
git commit -m "test(clanleague): add end-to-end ledger and ranking coverage"
```

---

## Spec coverage (self-review)

| Spec requirement | Task |
| --- | --- |
| Plugin jar separado (SC na raiz + ClanLeague irmão) | 1 |
| API Points/Query/Registry | 2, 6 |
| core/node + DDL só core | 3, 8 |
| MySQL global ledger + periods | 4, 5 |
| Identidade groupId+clanId | 2, 4, 10 |
| Idempotência operation_key | 4, 6 |
| Redis invalidação | 7, 8, 12 |
| Comandos admin | 9 |
| Menus só no SC node | 12 |
| Sem SC no eventos | 8, 13 |
| Sem outbox/TitansBattle/rewards exec | (não há tasks — YAGNI) |
| databaseId local | 10 |
| Soft-depend | 11 |

Type consistency: `LeagueClanRef`, `LeaguePointsRequest/Result/Status`, `LeagueScope`, services names reused across tasks 2→13.

No TitansBattle / outbox / league-only tasks by design.
