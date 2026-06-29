# Clan League Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build the Clan League system described in `docs/superpowers/specs/2026-06-18-clan-league-design.md`, including SQL-ledger rankings, monthly and season periods, rewards, commands, GUI views, and plugin-wide multi-instance sync through `sync.yml`.

**Architecture:** Add a focused `league` package for domain models, storage, period calculation, ranking, rewards, and orchestration. Keep durable league state in SQL through a `LeagueStorage` helper backed by `StorageManager`, wire commands through existing ACF auto-discovery, and keep multi-instance transport behind the existing `ProxyManager` facade.

**Tech Stack:** Java 8, Maven, Bukkit/Spigot API, ACF, JDBC `PreparedStatement`, Bukkit YAML configuration, Gson, optional Redis transport with a Java 8-compatible Jedis dependency.

---

## Objective, Constraints, And Assumptions

- Use the current spec file as the source of truth. It uses `sync.yml`; older notes about `league-local.yml` are superseded.
- Keep the implementation inside the current SimpleClans architecture and avoid unrelated refactors.
- Use SQL ledger rows as the only source of truth for league points. Do not add league point fields to `Clan`.
- Preserve BungeeCord behavior and add Redis as an alternate `ProxyManager` implementation.
- Keep `config.yml` for shared league gameplay settings and `sync.yml` for per-instance sync identity and reward-master settings.
- Add no dependency in the core league milestone. Add Jedis only in the Redis milestone.
- Commit checkpoints below are recommended if commits are allowed during execution. If the user says not to commit, skip only those commit steps.

## Current Code Anchors

- `src/main/java/net/sacredlabyrinth/phaed/simpleclans/SimpleClans.java`: constructs managers, always creates `BungeeManager`, starts tasks, and exposes manager getters.
- `src/main/java/net/sacredlabyrinth/phaed/simpleclans/commands/SCCommandManager.java`: registers dependencies, command replacements, command classes, contexts, conditions, and completions by package scan.
- `src/main/java/net/sacredlabyrinth/phaed/simpleclans/managers/StorageManager.java`: owns `DBCore`, startup DDL, imports data, table prefixing, and database save/update behavior.
- `src/main/java/net/sacredlabyrinth/phaed/simpleclans/managers/SettingsManager.java`: loads `config.yml`, exposes fixed config through `ConfigField`, and saves defaults.
- `src/main/java/net/sacredlabyrinth/phaed/simpleclans/proxy/ProxyManager.java`: facade for server name, online checks, chat/message fan-out, and clan/clan-player invalidations.
- `src/main/java/net/sacredlabyrinth/phaed/simpleclans/proxy/BungeeManager.java`: current BungeeCord plugin-message implementation.
- `src/main/java/net/sacredlabyrinth/phaed/simpleclans/ui/frames/MainFrame.java`: slot `2` is currently open and should receive the league entry.
- `src/main/resources/plugin.yml`: permission registration.
- `src/main/resources/config.yml`: shared settings defaults.
- `src/main/resources/messages.properties` and `src/main/resources/messages_pt_BR.properties`: command tokens, descriptions, and GUI/chat strings.
- `pom.xml`: Java 8 compiler target, resource includes, shaded dependencies.

## Execution Shape

Implement in two mergeable milestones:

1. **League Core:** SQL tables, domain logic, manager, rewards, tasks, commands, GUI, config, messages, permissions, and Bungee/no-op sync hooks.
2. **Redis Sync:** `sync.yml` transport selection, Redis-backed `ProxyManager`, presence, event envelopes, invalidation handling, and degraded-status reporting.

Do not start Redis work until League Core passes its focused tests and `.\mvnw.cmd test`.

---

### Task 1: League Domain Model And Pure Calculators

**Files:**
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/LeaguePeriodType.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/LeaguePeriodStatus.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueScope.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueOperation.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueRewardTarget.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueRewardRunStatus.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/LeaguePeriod.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/LeaguePointEntry.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueStanding.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueReward.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueRewardRun.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/LeaguePeriodCalculator.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueRankingCalculator.java`
- Test: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/league/LeaguePeriodCalculatorTest.java`
- Test: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueRankingCalculatorTest.java`

- [ ] **Step 1: Add enum values exactly matching persisted values**

```java
public enum LeaguePeriodType {
    MONTHLY,
    SEASON
}

public enum LeaguePeriodStatus {
    SCHEDULED,
    ACTIVE,
    CLOSED
}

public enum LeagueScope {
    MENSAL,
    TEMPORADA,
    AMBOS
}

public enum LeagueOperation {
    ADD,
    REMOVE
}

public enum LeagueRewardTarget {
    CLAN,
    LEADERS,
    MEMBERS
}

public enum LeagueRewardRunStatus {
    SUCCESS,
    FAILED
}
```

- [ ] **Step 2: Add immutable data classes**

Use constructors and getters only. Store datetimes as `java.time.LocalDateTime` in memory.

```java
public final class LeaguePeriod {
    private final long id;
    private final LeaguePeriodType type;
    private final String slug;
    private final String displayName;
    private final LocalDateTime startsAt;
    private final LocalDateTime endsAt;
    private final LeaguePeriodStatus status;
    private final LocalDateTime closedAt;
    private final String closedBy;
    private final boolean rewardsExecuted;
    private final LocalDateTime createdAt;
    private final String createdBy;
}
```

Create matching final fields and getters for `LeaguePointEntry`, `LeagueStanding`, `LeagueReward`, and `LeagueRewardRun` using the field names from the spec.

- [ ] **Step 3: Add monthly slug and date range tests**

```java
@Test
public void monthlyPeriodUsesConfiguredZone() {
    ZoneId zone = ZoneId.of("America/Sao_Paulo");
    Clock clock = Clock.fixed(Instant.parse("2026-06-15T12:00:00Z"), zone);

    LeaguePeriodCalculator calculator = new LeaguePeriodCalculator(zone, clock);
    LeaguePeriod period = calculator.currentMonthlyPeriod("Liga Mensal %month%/%year%", "system");

    assertEquals("monthly-2026-06", period.getSlug());
    assertEquals(LocalDateTime.of(2026, 6, 1, 0, 0), period.getStartsAt());
    assertEquals(LocalDateTime.of(2026, 7, 1, 0, 0), period.getEndsAt());
    assertEquals("Liga Mensal 06/2026", period.getDisplayName());
    assertEquals(LeaguePeriodStatus.ACTIVE, period.getStatus());
}
```

- [ ] **Step 4: Add season lifecycle calculation tests**

Cover:
- future start returns `SCHEDULED`;
- current window returns `ACTIVE`;
- end before or equal to start is rejected by `LeagueManager` in Task 4;
- overlap is rejected by `LeagueStorage` lookup plus `LeagueManager` validation in Task 4.

- [ ] **Step 5: Add ranking calculator tests**

Use entries where two clans end at the same total but one reaches that final total earlier.

```java
@Test
public void tieBreakerUsesFirstTimeFinalScoreWasReached() {
    List<LeaguePointEntry> entries = Arrays.asList(
            entry("abc", 10, LocalDateTime.of(2026, 6, 1, 10, 0)),
            entry("xyz", 5, LocalDateTime.of(2026, 6, 1, 9, 0)),
            entry("xyz", 5, LocalDateTime.of(2026, 6, 1, 11, 0))
    );

    List<LeagueStanding> standings = new LeagueRankingCalculator().rank(entries);

    assertEquals("abc", standings.get(0).getClanTag());
    assertEquals("xyz", standings.get(1).getClanTag());
    assertEquals(10, standings.get(0).getPoints());
}
```

- [ ] **Step 6: Implement calculators**

`LeaguePeriodCalculator` methods:
- `LeaguePeriod currentMonthlyPeriod(String displayNameFormat, String createdBy)`
- `String monthlySlug(LocalDate date)`
- `LocalDateTime startOfMonth(LocalDate date)`
- `LocalDateTime startOfNextMonth(LocalDate date)`

`LeagueRankingCalculator` methods:
- `List<LeagueStanding> rank(List<LeaguePointEntry> entries)`
- aggregate by `clanTag`;
- total points by sum of deltas;
- tie-break timestamp by first entry time at which running total equals final total;
- final tie by clan tag ascending.

- [ ] **Step 7: Run pure tests**

Run: `.\mvnw.cmd -Dtest=LeaguePeriodCalculatorTest,LeagueRankingCalculatorTest test`

Expected: new tests pass.

- [ ] **Step 8: Commit checkpoint**

```bash
git add src/main/java/net/sacredlabyrinth/phaed/simpleclans/league src/test/java/net/sacredlabyrinth/phaed/simpleclans/league
git commit -m "feat: add clan league domain model"
```

---

### Task 2: League And Sync Configuration Loading

**Files:**
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/managers/SettingsManager.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/managers/SyncSettingsManager.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/proxy/SyncMethod.java`
- Create: `src/main/resources/sync.yml`
- Modify: `src/main/resources/config.yml`
- Modify: `pom.xml`
- Test: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/managers/SyncSettingsManagerTest.java`

- [ ] **Step 1: Add shared league config fields to `SettingsManager.ConfigField`**

Add fixed `config.yml` values:

```java
LEAGUE_ENABLED("league.enabled", true),
LEAGUE_TIME_ZONE("league.time-zone", "America/Sao_Paulo"),
LEAGUE_AUTO_REWARDS("league.auto-rewards", true),
LEAGUE_REWARD_LOG_CONSOLE("league.reward-log.console", true),
LEAGUE_REWARD_LOG_FILE("league.reward-log.file", true),
LEAGUE_MONTHLY_DISPLAY_NAME_FORMAT("league.monthly.display-name-format", "Liga Mensal %month%/%year%");
```

Do not add dynamic reward sections to `ConfigField`; parse them directly from `settings.getConfig().getConfigurationSection("league.monthly.rewards")` and `settings.getConfig().getConfigurationSection("league.season.rewards")`.

- [ ] **Step 2: Create `SyncMethod`**

```java
public enum SyncMethod {
    NONE,
    BUNGEECORD,
    REDIS;

    public static SyncMethod fromConfig(String value) {
        if (value == null) {
            return NONE;
        }
        try {
            return SyncMethod.valueOf(value.trim().toUpperCase(Locale.ROOT).replace('-', '_'));
        } catch (IllegalArgumentException ex) {
            return NONE;
        }
    }
}
```

- [ ] **Step 3: Create `SyncSettingsManager` for `sync.yml`**

Responsibilities:
- save bundled `sync.yml` when missing;
- load and save local file;
- expose getters for `sync.method`, `sync.require-mysql`, Redis URI/channel/presence fields, `instance.server-id`, and `league.reward-master`;
- expose `reload()`;
- expose `isMultiInstanceRequested()`;
- expose `validate(SettingsManager settings)` returning warnings as strings.

Required getter names:

```java
public SyncMethod getMethod()
public boolean isRequireMysql()
public String getRedisUri()
public String getRedisChannel()
public String getPresencePrefix()
public int getReconnectSeconds()
public int getPresenceRefreshSeconds()
public int getPresenceTtlSeconds()
public String getServerId()
public boolean isRewardMaster()
public List<String> validate(SettingsManager settings)
```

- [ ] **Step 4: Add `sync.yml` defaults**

```yaml
sync:
  method: none
  require-mysql: true
  redis:
    uri: ""
    channel: "simpleclans:sync"
    presence-prefix: "simpleclans:presence"
    reconnect-seconds: 10
    presence-refresh-seconds: 15
    presence-ttl-seconds: 45

instance:
  server-id: "survival"

league:
  reward-master: true
```

- [ ] **Step 5: Add league defaults to `config.yml`**

Add one top-level `league:` section near other gameplay sections:

```yaml
league:
  enabled: true
  time-zone: America/Sao_Paulo
  auto-rewards: true
  reward-log:
    console: true
    file: true
  monthly:
    display-name-format: "Liga Mensal %month%/%year%"
    rewards:
      1:
        description:
          - "Premio do primeiro lugar"
        target: clan
        commands:
          - "broadcast Clan %clan_tag% venceu a Liga Mensal"
      2:
        description: []
        target: leaders
        commands: []
  season:
    rewards:
      1:
        description:
          - "Premio do campeao da temporada"
        target: members
        commands: []
```

- [ ] **Step 6: Include `sync.yml` in Maven resources**

In `pom.xml`, add:

```xml
<include>sync.yml</include>
```

inside the existing `src/main/resources` includes.

- [ ] **Step 7: Add config tests**

Test:
- `method: redis` maps to `SyncMethod.REDIS`;
- unknown method maps to `NONE` and produces a warning;
- `sync.method=redis` with empty URI produces a warning;
- `sync.require-mysql=true`, method not `none`, and `mysql.enable=false` produces a warning;
- empty `instance.server-id` produces a warning when method is not `none`.

- [ ] **Step 8: Run config tests**

Run: `.\mvnw.cmd -Dtest=SyncSettingsManagerTest test`

Expected: new tests pass.

- [ ] **Step 9: Commit checkpoint**

```bash
git add pom.xml src/main/resources/config.yml src/main/resources/sync.yml src/main/java/net/sacredlabyrinth/phaed/simpleclans/managers/SettingsManager.java src/main/java/net/sacredlabyrinth/phaed/simpleclans/managers/SyncSettingsManager.java src/main/java/net/sacredlabyrinth/phaed/simpleclans/proxy/SyncMethod.java src/test/java/net/sacredlabyrinth/phaed/simpleclans/managers/SyncSettingsManagerTest.java
git commit -m "feat: add clan league configuration"
```

---

### Task 3: League Storage Helper And DDL

**Files:**
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/managers/StorageManager.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueStorage.java`
- Test: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueStorageSqlTest.java`

- [ ] **Step 1: Add narrow accessors to `StorageManager`**

Keep `StorageManager` owner of the database connection but expose only what league storage needs:

```java
public Connection getConnection() {
    return core.getConnection();
}

public String getTableName(String name) {
    return getPrefixedTable(name);
}

public boolean isUsingMysql() {
    return plugin.getSettingsManager().is(MYSQL_ENABLE);
}
```

Do not change existing clan/player/kills SQL in this task.

- [ ] **Step 2: Create `LeagueStorage#createTables()`**

Call it from `StorageManager.initiateDB()` after existing clan/player/kills table creation succeeds.

MySQL table definitions:

```sql
CREATE TABLE IF NOT EXISTS `%s` (
  `id` bigint(20) NOT NULL auto_increment,
  `type` varchar(16) NOT NULL,
  `slug` varchar(64) NOT NULL,
  `display_name` varchar(255) NOT NULL,
  `starts_at` datetime NOT NULL,
  `ends_at` datetime NOT NULL,
  `status` varchar(16) NOT NULL,
  `closed_at` datetime NULL,
  `closed_by` varchar(64) NULL,
  `rewards_executed` tinyint(1) default '0',
  `created_at` datetime NOT NULL,
  `created_by` varchar(64) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_sc_league_period_slug` (`slug`)
);
```

SQLite must use `id INTEGER PRIMARY KEY AUTOINCREMENT` and `TEXT` types where MySQL uses `varchar`.

Create equivalent DDL for:
- `league_point_entries`;
- `league_reward_runs`;
- indexes for `period_id`, `clan_tag`, `status`, and unique nullable `success_key`.

- [ ] **Step 3: Implement period methods with `PreparedStatement`**

Required methods:

```java
public LeaguePeriod findPeriodBySlug(String slug)
public LeaguePeriod findCurrentMonthly(LocalDateTime now)
public LeaguePeriod findActiveSeason(LocalDateTime now)
public List<LeaguePeriod> findOverlappingSeasons(LocalDateTime start, LocalDateTime end)
public LeaguePeriod insertPeriod(LeaguePeriod period)
public void updatePeriodStatus(long periodId, LeaguePeriodStatus status, LocalDateTime closedAt, String closedBy)
public void markRewardsExecuted(long periodId)
public List<LeaguePeriod> findExpiredOpenPeriods(LocalDateTime now)
public List<LeaguePeriod> findClosedPeriods(LeaguePeriodType type, int limit)
```

- [ ] **Step 4: Implement ledger methods with `PreparedStatement`**

Required methods:

```java
public LeaguePointEntry insertPointEntry(LeaguePointEntry entry)
public List<LeaguePointEntry> findPointEntries(long periodId)
public List<LeaguePointEntry> findPointEntries(long periodId, String clanTag)
public List<LeaguePointEntry> findAuditEntries(String clanTag, String periodSlug)
```

- [ ] **Step 5: Implement reward-run methods with `PreparedStatement`**

Required methods:

```java
public LeagueRewardRun insertRewardRun(LeagueRewardRun run)
public boolean successKeyExists(String successKey)
public List<LeagueRewardRun> findRewardRuns(long periodId)
public List<LeagueRewardRun> findFailedRewardRuns(long periodId)
```

- [ ] **Step 6: Add SQL string tests**

`LeagueStorageSqlTest` should verify:
- prefixed table names are used for all three tables;
- MySQL DDL contains `auto_increment`;
- SQLite DDL contains `AUTOINCREMENT`;
- reward runs unique index targets `success_key`;
- no new SQL method builds user-supplied values through string concatenation.

- [ ] **Step 7: Run storage tests**

Run: `.\mvnw.cmd -Dtest=LeagueStorageSqlTest test`

Expected: new tests pass.

- [ ] **Step 8: Commit checkpoint**

```bash
git add src/main/java/net/sacredlabyrinth/phaed/simpleclans/managers/StorageManager.java src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueStorage.java src/test/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueStorageSqlTest.java
git commit -m "feat: add clan league storage"
```

---

### Task 4: League Manager Core Behavior

**Files:**
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/managers/LeagueManager.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueException.java`
- Test: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/managers/LeagueManagerTest.java`

- [ ] **Step 1: Create `LeagueException`**

```java
public final class LeagueException extends Exception {
    private final String messageKey;

    public LeagueException(String messageKey) {
        super(messageKey);
        this.messageKey = messageKey;
    }

    public String getMessageKey() {
        return messageKey;
    }
}
```

- [ ] **Step 2: Create `LeagueManager` constructor and dependencies**

Constructor inputs:
- `SimpleClans plugin`;
- `LeagueStorage storage`;
- `LeaguePeriodCalculator periodCalculator`;
- `LeagueRankingCalculator rankingCalculator`.

Core fields:
- `ZoneId timeZone`;
- `boolean enabled`;
- `LeagueStorage storage`.

- [ ] **Step 3: Implement period lifecycle methods**

Required methods:

```java
public void reload()
public boolean isEnabled()
public LeaguePeriod ensureCurrentMonthlyPeriod()
public LeaguePeriod createSeason(String slug, LocalDateTime start, LocalDateTime end, String displayName, String createdBy) throws LeagueException
public void promoteScheduledSeasons()
public void closeExpiredPeriods()
public void closeSeason(String slug, String closedBy) throws LeagueException
public LeaguePeriod resolvePeriod(LeaguePeriodType type, String slug) throws LeagueException
```

Validation keys:
- `league.disabled`;
- `league.season.slug.invalid`;
- `league.season.slug.exists`;
- `league.season.dates.invalid`;
- `league.season.overlaps`;
- `league.season.not.found`.

- [ ] **Step 4: Implement point ledger methods**

Required methods:

```java
public List<LeaguePointEntry> addPoints(Clan clan, int points, LeagueScope scope, String reason, String createdBy) throws LeagueException
public List<LeaguePointEntry> removePoints(Clan clan, int points, LeagueScope scope, String reason, String createdBy) throws LeagueException
public List<LeagueStanding> getStandings(LeaguePeriod period)
public List<LeaguePointEntry> getPublicHistory(LeaguePeriod period, String clanTag)
public List<LeaguePointEntry> getAuditEntries(String clanTag, String periodSlug)
```

Validation:
- points must be greater than zero;
- reason must not be blank;
- `TEMPORADA` and `AMBOS` require an active season;
- `AMBOS` writes one ledger row for the current monthly period and one for the active season.

- [ ] **Step 5: Publish league invalidations**

After each successful durable write, call new `ProxyManager` methods from Task 8:

```java
plugin.getProxyManager().sendLeaguePeriodUpdate(period.getSlug());
plugin.getProxyManager().sendLeaguePointsUpdate(period.getSlug(), clan.getTag());
```

These methods are no-ops for single-server mode and Bungee initially.

- [ ] **Step 6: Add manager tests**

Tests should use a fake `LeagueStorage`:
- monthly period is inserted if missing;
- scheduled season promotes at start time;
- expired season closes;
- duplicate slug fails;
- overlap fails;
- addpoints monthly writes positive delta;
- removepoints monthly writes negative delta;
- `TEMPORADA` fails with no active season;
- `AMBOS` writes two rows when active season exists.

- [ ] **Step 7: Run manager tests**

Run: `.\mvnw.cmd -Dtest=LeagueManagerTest test`

Expected: new tests pass.

- [ ] **Step 8: Commit checkpoint**

```bash
git add src/main/java/net/sacredlabyrinth/phaed/simpleclans/managers/LeagueManager.java src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueException.java src/test/java/net/sacredlabyrinth/phaed/simpleclans/managers/LeagueManagerTest.java
git commit -m "feat: add clan league manager"
```

---

### Task 5: Rewards, Duplicate Protection, And Reward Logs

**Files:**
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueRewardParser.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueRewardRunner.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueRewardLogWriter.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/managers/LeagueManager.java`
- Test: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueRewardParserTest.java`
- Test: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueRewardRunnerTest.java`

- [ ] **Step 1: Parse rewards from `config.yml`**

`LeagueRewardParser` methods:

```java
public List<LeagueReward> parseMonthlyRewards(FileConfiguration config)
public List<LeagueReward> parseSeasonRewards(FileConfiguration config)
```

Rules:
- section keys are numeric positions;
- target values map case-insensitively to `CLAN`, `LEADERS`, or `MEMBERS`;
- missing description becomes empty list;
- missing commands becomes empty list;
- invalid target logs a warning and skips that reward.

- [ ] **Step 2: Add reward expansion**

`LeagueRewardRunner` must expand recipients:
- `CLAN`: one recipient key `clan:<tag>`, no player UUID;
- `LEADERS`: one recipient per current leader UUID;
- `MEMBERS`: one recipient per current member UUID.

Use current clan membership only for recipient expansion. Historical ranking still comes from SQL snapshots.

- [ ] **Step 3: Add deterministic success key**

```java
private String successKey(LeaguePeriod period, int position, String clanTag,
                          LeagueRewardTarget target, String recipientKey, String command) {
    return period.getSlug() + "|" + position + "|" + clanTag + "|" + target.name()
            + "|" + recipientKey + "|" + command;
}
```

Before command dispatch, skip if `LeagueStorage.successKeyExists(successKey)` returns true.

- [ ] **Step 4: Execute reward commands on the primary thread**

Use `Bukkit.getScheduler().runTask(plugin, () -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(), parsedCommand));` when not already on the primary thread.

Persist:
- `SUCCESS` with non-null success key after command dispatch does not throw;
- `FAILED` with null success key and summarized error when expansion or dispatch fails.

- [ ] **Step 5: Add reward log writer**

Log directory:

```java
new File(plugin.getDataFolder(), "league-rewards")
```

Log line fields:

```text
timestamp | server-id | period-slug | position | clan-tag | target | player | command | status | error
```

Use `plugin.getSyncSettingsManager().getServerId()` for server id once Task 8 wires the manager.

- [ ] **Step 6: Add reward tests**

Tests:
- parser reads monthly rewards for positions `1` and `2`;
- empty commands produce informational reward with no dispatch;
- clan target uses `recipient_key=clan:<tag>`;
- leader and member targets use UUID recipient keys;
- duplicate success key prevents second command dispatch;
- failed command records `FAILED` and null success key.

- [ ] **Step 7: Run reward tests**

Run: `.\mvnw.cmd -Dtest=LeagueRewardParserTest,LeagueRewardRunnerTest test`

Expected: new tests pass.

- [ ] **Step 8: Commit checkpoint**

```bash
git add src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueRewardParser.java src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueRewardRunner.java src/main/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueRewardLogWriter.java src/main/java/net/sacredlabyrinth/phaed/simpleclans/managers/LeagueManager.java src/test/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueRewardParserTest.java src/test/java/net/sacredlabyrinth/phaed/simpleclans/league/LeagueRewardRunnerTest.java
git commit -m "feat: add clan league rewards"
```

---

### Task 6: Public And Admin Commands

**Files:**
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/commands/general/LeagueCommands.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/commands/staff/LeagueAdminCommands.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/commands/completions/LeaguePeriodCompletion.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/commands/SCCommandManager.java`
- Modify: `src/main/resources/messages.properties`
- Modify: `src/main/resources/messages_pt_BR.properties`
- Modify: `src/main/resources/plugin.yml`

- [ ] **Step 1: Add ACF command tokens**

Add to `SCCommandManager.SUBCOMMANDS`:

```java
"liga", "ranking", "mensal", "temporada", "historico", "premios",
"season", "close", "addpoints", "removepoints", "entries", "rewards", "run"
```

Keep the fallback behavior that appends the English token.

- [ ] **Step 2: Register `LeagueManager` dependency**

In `SCCommandManager.registerDependencies()` add:

```java
registerDependency(LeagueManager.class, plugin.getLeagueManager());
```

- [ ] **Step 3: Add public command class**

Use:

```java
@CommandAlias("%clan")
@Conditions("%basic_conditions")
public class LeagueCommands extends BaseCommand {
    @Dependency private LeagueManager leagueManager;

    @Subcommand("%liga")
    @CommandPermission("simpleclans.anyone.league")
    @Description("{@@command.description.league}")
    public void summary(CommandSender sender) { ... }
}
```

Commands:
- `/clan liga`;
- `/clan liga ranking [mensal|temporada] [periodo]`;
- `/clan liga clan <clan> [mensal|temporada] [periodo]`;
- `/clan liga historico [mensal|temporada]`;
- `/clan liga premios [mensal|temporada] [periodo]`.

Use `ChatBlock` table output and existing `ClanInput` for clan parameters.

- [ ] **Step 4: Add admin command class**

Use:

```java
@CommandAlias("%clan")
@Conditions("%basic_conditions")
public class LeagueAdminCommands extends BaseCommand {
    @Dependency private LeagueManager leagueManager;
}
```

Commands:
- `/clan admin liga season create <slug> <start> <end> <displayName>`;
- `/clan admin liga season close <slug>`;
- `/clan admin liga addpoints <clan> <points> <scope> <reason>`;
- `/clan admin liga removepoints <clan> <points> <scope> <reason>`;
- `/clan admin liga entries <clan> [periodo]`;
- `/clan admin liga rewards run <periodo>`;
- `/clan admin liga rewards status <periodo>`;
- `/clan admin liga reload`.

Use `@Single` on trailing `displayName` and `reason`.

- [ ] **Step 5: Add command error handling**

Map `LeagueException.getMessageKey()` to `lang(key, sender)` and send with red color.

Required message keys:
- `league.disabled`;
- `league.clan.not.found`;
- `league.points.must.be.positive`;
- `league.reason.required`;
- `league.active.season.required`;
- `league.season.slug.invalid`;
- `league.season.slug.exists`;
- `league.season.dates.invalid`;
- `league.season.overlaps`;
- `league.period.not.found`;
- `league.rewards.non.master`;

- [ ] **Step 6: Add permissions**

Add to `plugin.yml`:

```yaml
  simpleclans.anyone.league:
    description: Can view clan league
  simpleclans.admin.league:
    description: Can manage clan league
```

Add children:
- `simpleclans.anyone.league` under `simpleclans.anyone.*`;
- `simpleclans.admin.league` under `simpleclans.admin.*`.

- [ ] **Step 7: Add command descriptions and Portuguese aliases**

`messages.properties` should keep English tokens:

```properties
liga.command=league
ranking.command=ranking
mensal.command=monthly
temporada.command=season
historico.command=history
premios.command=rewards
season.command=season
close.command=close
addpoints.command=addpoints
removepoints.command=removepoints
entries.command=entries
rewards.command=rewards
run.command=run
command.description.league=Shows clan league summary
```

`messages_pt_BR.properties` should make Portuguese primary with fallback from ACF:

```properties
liga.command=liga
ranking.command=ranking
mensal.command=mensal
temporada.command=temporada
historico.command=historico
premios.command=premios
season.command=temporada
close.command=fechar
addpoints.command=adicionarpontos
removepoints.command=removerpontos
entries.command=entradas
rewards.command=premios
run.command=executar
command.description.league=Mostra o resumo da liga dos clas
```

- [ ] **Step 8: Run command compile validation**

Run: `.\mvnw.cmd -DskipTests compile`

Expected: compile succeeds.

- [ ] **Step 9: Commit checkpoint**

```bash
git add src/main/java/net/sacredlabyrinth/phaed/simpleclans/commands/general/LeagueCommands.java src/main/java/net/sacredlabyrinth/phaed/simpleclans/commands/staff/LeagueAdminCommands.java src/main/java/net/sacredlabyrinth/phaed/simpleclans/commands/completions/LeaguePeriodCompletion.java src/main/java/net/sacredlabyrinth/phaed/simpleclans/commands/SCCommandManager.java src/main/resources/messages.properties src/main/resources/messages_pt_BR.properties src/main/resources/plugin.yml
git commit -m "feat: add clan league commands"
```

---

### Task 7: GUI Frames

**Files:**
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/ui/frames/MainFrame.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/ui/frames/LeagueFrame.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/ui/frames/LeagueRankingFrame.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/ui/frames/LeagueClanDetailsFrame.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/ui/frames/LeagueHistoryFrame.java`
- Modify: `src/main/resources/messages.properties`
- Modify: `src/main/resources/messages_pt_BR.properties`

- [ ] **Step 1: Add MainFrame slot 2 entry**

In `MainFrame.createComponents()`, add `addLeague();` between clan component and leaderboard.

```java
private void addLeague() {
    if (!plugin.getSettingsManager().is(LEAGUE_ENABLED)) {
        return;
    }
    SCComponent league = new SCComponentImpl(
            lang("gui.main.league.title", getViewer()),
            Collections.singletonList(lang("gui.main.league.lore", getViewer())),
            XMaterial.EMERALD,
            2);
    league.setPermission(ClickType.LEFT, "simpleclans.anyone.league");
    league.setListener(ClickType.LEFT, () -> InventoryDrawer.open(new LeagueFrame(this, getViewer())));
    add(league);
}
```

- [ ] **Step 2: Create `LeagueFrame`**

Show:
- current monthly period;
- active season if present;
- history button;
- ranking button.

Use `XMaterial.CLOCK` for periods, `XMaterial.BOOK` for history, and `XMaterial.GOLD_INGOT` for ranking.

- [ ] **Step 3: Create `LeagueRankingFrame`**

Use `Paginator` like `LeaderboardFrame`.

Each clan item lore:
- position;
- clan tag/name;
- points;
- tie-breaker timestamp or tie-break hint;
- period display name.

Left-click opens `LeagueClanDetailsFrame`.

- [ ] **Step 4: Create `LeagueClanDetailsFrame`**

Public lore rows:
- total points;
- position;
- date;
- points delta;
- reason.

If viewer has `simpleclans.admin.league`, include:
- author;
- server;
- entry id;
- operation.

- [ ] **Step 5: Create `LeagueHistoryFrame`**

Show closed monthly and season periods.

Left-click opens final `LeagueRankingFrame`.

- [ ] **Step 6: Add GUI message keys**

Required keys:
- `gui.main.league.title`;
- `gui.main.league.lore`;
- `gui.league.title`;
- `gui.league.monthly.title`;
- `gui.league.season.title`;
- `gui.league.history.title`;
- `gui.league.ranking.title`;
- `gui.league.clan.details.title`;
- `gui.league.points`;
- `gui.league.participants`;
- `gui.league.rewards`;

- [ ] **Step 7: Run compile validation**

Run: `.\mvnw.cmd -DskipTests compile`

Expected: compile succeeds.

- [ ] **Step 8: Commit checkpoint**

```bash
git add src/main/java/net/sacredlabyrinth/phaed/simpleclans/ui/frames/MainFrame.java src/main/java/net/sacredlabyrinth/phaed/simpleclans/ui/frames/LeagueFrame.java src/main/java/net/sacredlabyrinth/phaed/simpleclans/ui/frames/LeagueRankingFrame.java src/main/java/net/sacredlabyrinth/phaed/simpleclans/ui/frames/LeagueClanDetailsFrame.java src/main/java/net/sacredlabyrinth/phaed/simpleclans/ui/frames/LeagueHistoryFrame.java src/main/resources/messages.properties src/main/resources/messages_pt_BR.properties
git commit -m "feat: add clan league gui"
```

---

### Task 8: Plugin Wiring, Task Lifecycle, And Base Sync Hooks

**Files:**
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/SimpleClans.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/proxy/ProxyManager.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/proxy/BungeeManager.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/proxy/NoOpProxyManager.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/tasks/LeagueTask.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/commands/staff/StaffCommands.java`

- [ ] **Step 1: Add fields and getters to `SimpleClans`**

```java
private SyncSettingsManager syncSettingsManager;
private LeagueManager leagueManager;

public SyncSettingsManager getSyncSettingsManager() {
    return syncSettingsManager;
}

public LeagueManager getLeagueManager() {
    return leagueManager;
}
```

- [ ] **Step 2: Load sync settings before selecting proxy**

In `onEnable()`:
- create `settingsManager`;
- create `syncSettingsManager`;
- select `proxyManager` from `syncSettingsManager.getMethod()`;
- create `storageManager`;
- create `leagueManager` after `storageManager`;
- create `SCCommandManager` after `leagueManager`.

Selection behavior:
- `NONE`: `NoOpProxyManager`;
- `BUNGEECORD`: `BungeeManager`;
- `REDIS`: temporary `NoOpProxyManager` until Task 11 creates `RedisManager`.

- [ ] **Step 3: Extend `ProxyManager` with league hooks and lifecycle**

Add default methods:

```java
default void start() {
}

default void stop() {
}

default void sendLeaguePeriodUpdate(String periodSlug) {
}

default void sendLeaguePointsUpdate(String periodSlug, String clanTag) {
}

default void sendLeagueRewardRunUpdate(String periodSlug) {
}

default String getStatus() {
    return "ok";
}
```

Keep existing implementors source-compatible through default methods.

- [ ] **Step 4: Move Bungee channel startup into `BungeeManager.start()`**

Constructor should only assign fields.

`start()` should perform current channel registration, player-list task, and server-name request if `performance.use-bungeecord` is true or `sync.method=bungeecord`.

`stop()` should unregister plugin channels.

- [ ] **Step 5: Create `NoOpProxyManager`**

Behavior:
- `getServerName()` returns `plugin.getSyncSettingsManager().getServerId()`;
- `isOnline(name)` checks local `Bukkit.getPlayerExact(name)`;
- `sendMessage("ALL", message)` sends to local players only;
- `sendMessage(player, message)` sends to local player only;
- update/delete methods do nothing.

- [ ] **Step 6: Add `LeagueTask`**

Run every 5 minutes:
- `leagueManager.ensureCurrentMonthlyPeriod()`;
- `leagueManager.promoteScheduledSeasons()`;
- `leagueManager.closeExpiredPeriods()`;
- if `league.auto-rewards=true` and `syncSettingsManager.isRewardMaster()`, run pending rewards.

Use `runTaskTimerAsynchronously(plugin, 20L, 5L * 60L * 20L)` for DB-heavy checks and switch reward dispatch to primary thread inside `LeagueRewardRunner`.

- [ ] **Step 7: Wire reload**

In `StaffCommands.reload()` after `settings.loadAndSave()`:

```java
plugin.getSyncSettingsManager().reload();
plugin.getLeagueManager().reload();
plugin.getLeagueManager().ensureCurrentMonthlyPeriod();
```

- [ ] **Step 8: Wire disable**

In `SimpleClans.onDisable()`:

```java
if (proxyManager != null) {
    proxyManager.stop();
}
```

- [ ] **Step 9: Run compile validation**

Run: `.\mvnw.cmd -DskipTests compile`

Expected: compile succeeds.

- [ ] **Step 10: Commit checkpoint**

```bash
git add src/main/java/net/sacredlabyrinth/phaed/simpleclans/SimpleClans.java src/main/java/net/sacredlabyrinth/phaed/simpleclans/proxy/ProxyManager.java src/main/java/net/sacredlabyrinth/phaed/simpleclans/proxy/BungeeManager.java src/main/java/net/sacredlabyrinth/phaed/simpleclans/proxy/NoOpProxyManager.java src/main/java/net/sacredlabyrinth/phaed/simpleclans/tasks/LeagueTask.java src/main/java/net/sacredlabyrinth/phaed/simpleclans/commands/staff/StaffCommands.java
git commit -m "feat: wire clan league lifecycle"
```

---

### Task 9: League Core Integration Validation

**Files:**
- Modify only files from Tasks 1 through 8 if validation finds compile or test issues.

- [ ] **Step 1: Run all tests**

Run: `.\mvnw.cmd test`

Expected: all tests pass.

- [ ] **Step 2: Run package build**

Run: `.\mvnw.cmd package`

Expected: shaded jar builds at `target/SimpleClans.jar`.

- [ ] **Step 3: Manual server checklist**

Verify on a test server:
- startup creates `league_periods`, `league_point_entries`, and `league_reward_runs`;
- `/clan liga` shows monthly summary;
- `/clan admin liga season create verao-2026 2026-07-01T00:00 2026-08-01T00:00 Verao 2026` creates a season;
- `/clan admin liga addpoints <clan> 10 mensal teste` writes one row;
- `/clan admin liga addpoints <clan> 5 ambos teste` writes monthly and season rows when active season exists;
- `/clan liga ranking mensal` orders by points and tie-breaker;
- `/clan admin liga rewards run <periodo>` refuses on non-master and runs on master;
- reward log file is created under `plugins/SimpleClans/league-rewards/<period-slug>.txt`;
- MainFrame slot `2` opens league GUI.

- [ ] **Step 4: Commit checkpoint**

```bash
git status --short
git commit -m "test: validate clan league core"
```

Only commit if validation produced intentional edits.

---

### Task 10: Redis Dependency And Sync Message Model

**Files:**
- Modify: `pom.xml`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/proxy/redis/RedisSyncMessage.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/proxy/redis/RedisSyncMessageType.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/proxy/redis/RedisSyncCodec.java`
- Test: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/proxy/redis/RedisSyncCodecTest.java`

- [ ] **Step 1: Add Jedis dependency and shade relocation**

Add:

```xml
<dependency>
    <groupId>redis.clients</groupId>
    <artifactId>jedis</artifactId>
    <version>3.9.0</version>
</dependency>
```

Add shade relocation:

```xml
<relocation>
    <pattern>redis.clients.jedis</pattern>
    <shadedPattern>net.sacredlabyrinth.phaed.simpleclans.jedis</shadedPattern>
</relocation>
<relocation>
    <pattern>org.apache.commons.pool2</pattern>
    <shadedPattern>net.sacredlabyrinth.phaed.simpleclans.commons.pool2</shadedPattern>
</relocation>
```

- [ ] **Step 2: Add Redis event types**

```java
public enum RedisSyncMessageType {
    CLAN_CHANGED,
    CLAN_DELETED,
    CLANPLAYER_CHANGED,
    CLANPLAYER_DELETED,
    LEAGUE_PERIOD_CHANGED,
    LEAGUE_POINTS_CHANGED,
    LEAGUE_REWARD_RUN_CHANGED,
    CHAT_MESSAGE,
    BROADCAST_MESSAGE,
    PRIVATE_MESSAGE
}
```

- [ ] **Step 3: Add event envelope**

Fields:
- `version`;
- `type`;
- `sourceServerId`;
- `eventId`;
- `createdAt`;
- `clanTag`;
- `playerUuid`;
- `playerName`;
- `periodSlug`;
- `payload`.

Use `version="v1"` for all emitted messages.

- [ ] **Step 4: Add codec tests**

Tests:
- serializes and deserializes `LEAGUE_POINTS_CHANGED`;
- ignores unsupported `version`;
- `isSelfEvent(localServerId)` returns true when `sourceServerId` matches;
- transient payload survives round trip.

- [ ] **Step 5: Run codec tests**

Run: `.\mvnw.cmd -Dtest=RedisSyncCodecTest test`

Expected: new tests pass.

- [ ] **Step 6: Commit checkpoint**

```bash
git add pom.xml src/main/java/net/sacredlabyrinth/phaed/simpleclans/proxy/redis src/test/java/net/sacredlabyrinth/phaed/simpleclans/proxy/redis/RedisSyncCodecTest.java
git commit -m "feat: add redis sync message model"
```

---

### Task 11: Redis-Backed ProxyManager

**Files:**
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/proxy/RedisManager.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/proxy/redis/RedisPresenceService.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/proxy/redis/RedisSubscriber.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/SimpleClans.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/listeners/SCPlayerListener.java`
- Test: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/proxy/RedisManagerTest.java`

- [ ] **Step 1: Select `RedisManager` when configured**

In `SimpleClans` proxy selection:

```java
case REDIS:
    proxyManager = new RedisManager(this);
    break;
```

Call `proxyManager.start()` after `storageManager.importFromDatabase()` and after `leagueManager` exists so invalidation handlers can reload durable state.

- [ ] **Step 2: Implement Redis connection lifecycle**

`RedisManager.start()`:
- validates Redis URI is non-empty;
- creates publisher Jedis pool;
- starts subscriber on async scheduler;
- starts presence refresh task;
- sets status to `ok`.

On connection failure:
- log warning with reconnect seconds;
- status becomes `degraded`;
- durable database writes continue.

- [ ] **Step 3: Implement presence**

Presence key:

```text
<presence-prefix>:<lowercase-player-name>
```

Value:

```text
<server-id>|<player-uuid>|<timestamp>
```

Refresh online players every `presence-refresh-seconds` with TTL `presence-ttl-seconds`.

On player join and quit in `SCPlayerListener`, call:

```java
plugin.getProxyManager().refreshPresence(player);
```

Add a default no-op method to `ProxyManager`:

```java
default void refreshPresence(Player player) {
}
```

- [ ] **Step 4: Implement `isOnline`**

`RedisManager.isOnline(playerName)`:
- checks local `Bukkit.getPlayerExact(playerName)` first;
- checks Redis presence key second;
- returns false if Redis is degraded and the player is not local.

- [ ] **Step 5: Implement transient messaging**

`sendMessage(SCMessage)` publishes `CHAT_MESSAGE`.

`sendMessage("ALL", message)` sends local broadcast and publishes `BROADCAST_MESSAGE`.

`sendMessage(playerName, message)` sends locally if online on this server; otherwise publishes `PRIVATE_MESSAGE` with target player.

Subscriber delivery must run Bukkit-facing message sends on the primary thread.

- [ ] **Step 6: Implement durable invalidations**

Publish after durable writes only:
- `sendUpdate(Clan)` -> `CLAN_CHANGED`;
- `sendDelete(Clan)` -> `CLAN_DELETED`;
- `sendUpdate(ClanPlayer)` -> `CLANPLAYER_CHANGED`;
- `sendDelete(ClanPlayer)` -> `CLANPLAYER_DELETED`;
- league period, points, reward run methods from Task 8.

Subscriber behavior:
- ignore self events;
- for clan changes, call existing storage retrieval/import paths for that clan;
- for clan deletes, remove local in-memory clan;
- for clan-player changes, reload player by UUID;
- for clan-player deletes, remove local in-memory player;
- for league events, clear any league short-lived cache or reload from MySQL through `LeagueManager`.

- [ ] **Step 7: Add status output**

Expose `proxyManager.getStatus()` through `/clan admin liga reload` output and `/clan admin liga rewards status <periodo>`.

Status values:
- `ok`;
- `disabled`;
- `degraded: <reason>`.

- [ ] **Step 8: Add Redis manager tests with fakes**

Tests without live Redis:
- self event is ignored;
- `getServerName()` returns `sync.yml` server id;
- durable invalidation calls storage reload callback;
- degraded status keeps local online checks working;
- private message event routes to target player name in payload.

- [ ] **Step 9: Run Redis tests**

Run: `.\mvnw.cmd -Dtest=RedisSyncCodecTest,RedisManagerTest test`

Expected: new tests pass.

- [ ] **Step 10: Commit checkpoint**

```bash
git add src/main/java/net/sacredlabyrinth/phaed/simpleclans/proxy/RedisManager.java src/main/java/net/sacredlabyrinth/phaed/simpleclans/proxy/redis/RedisPresenceService.java src/main/java/net/sacredlabyrinth/phaed/simpleclans/proxy/redis/RedisSubscriber.java src/main/java/net/sacredlabyrinth/phaed/simpleclans/SimpleClans.java src/main/java/net/sacredlabyrinth/phaed/simpleclans/listeners/SCPlayerListener.java src/test/java/net/sacredlabyrinth/phaed/simpleclans/proxy/RedisManagerTest.java
git commit -m "feat: add redis multi-instance sync"
```

---

### Task 12: Final Validation And Manual Review

**Files:**
- Modify only files already touched by this implementation if validation exposes concrete issues.

- [ ] **Step 1: Run full test suite**

Run: `.\mvnw.cmd test`

Expected: all tests pass.

- [ ] **Step 2: Run package build**

Run: `.\mvnw.cmd package`

Expected: `target/SimpleClans.jar` is produced.

- [ ] **Step 3: Review generated resources**

Check:
- `target/classes/config.yml` includes `league:`;
- `target/classes/sync.yml` exists;
- `target/classes/plugin.yml` includes league permissions;
- `target/classes/messages.properties` and `target/classes/messages_pt_BR.properties` include all new command tokens and GUI keys.

- [ ] **Step 4: Manual single-server validation**

Use SQLite or MySQL with `sync.method=none`:
- plugin starts without BungeeCord;
- `/clan liga` works;
- admin add/remove points works;
- reward retry works on reward master;
- GUI opens from slot `2`.

- [ ] **Step 5: Manual Bungee validation**

Use shared MySQL and `sync.method=bungeecord`:
- existing clan chat and update propagation still work;
- `ProxyManager.getServerName()` still behaves as before for Bungee path;
- league audit rows use `sync.yml` server id, not plugin-message server name.

- [ ] **Step 6: Manual Redis validation**

Use shared MySQL, `sync.method=redis`, and a Redis URI:
- plugin starts without BungeeCord;
- presence lookup works across two instances;
- clan update/delete invalidates other instance;
- clan-player update/delete invalidates other instance;
- clan chat, ally chat, broadcast, and private message fan-out work;
- league points update invalidates other instance;
- Redis shutdown changes status to degraded and local operations continue;
- Redis reconnect returns status to ok.

- [ ] **Step 7: Manual reward-master validation**

Use two instances with shared MySQL:
- one `league.reward-master=true`, one false;
- non-master closes period and leaves rewards pending;
- master executes pending rewards;
- duplicate master misconfiguration logs a warning;
- unique `success_key` prevents duplicate successful command execution.

- [ ] **Step 8: Final repository checks**

Run:

```bash
git diff --check
git status --short
```

Expected:
- no whitespace errors;
- changed files match this plan.

---

## Spec Coverage Review

- Monthly and season periods: Tasks 1, 3, 4, 8.
- SQL ledger and historical audit: Tasks 1, 3, 4, 6.
- Ranking order and tie-breaker: Tasks 1 and 4.
- Rewards, retry, duplicate prevention, and logs: Tasks 3, 5, 8, 12.
- Public and admin commands: Task 6.
- Localized command tokens and descriptions: Task 6.
- Clan menu views: Task 7.
- `config.yml` shared league settings: Task 2.
- `sync.yml` local identity, Redis config, and reward-master: Tasks 2, 8, 11.
- Bungee preservation and no-op single-server mode: Task 8.
- Redis pub/sub, presence, fan-out, invalidation, and degraded status: Tasks 10 and 11.
- MySQL requirement for multi-instance mode: Tasks 2, 8, 11, 12.
- Final validation command `.\mvnw.cmd test`: Task 12.

## Residual Risks

- `StorageManager` currently contains legacy SQL string concatenation. New league SQL must use `PreparedStatement`, but this plan does not rewrite unrelated storage methods.
- Redis invalidation requires careful ordering with `performance.save-periodically=true`. If existing clan/player update paths defer persistence, publish invalidation from the durable save path or force immediate persistence for multi-instance-visible writes.
- GUI tests are not practical with the current test harness. Compile validation plus manual server review cover GUI integration.
- Reward command success can only mean Bukkit accepted dispatch. Plugin command side effects may still fail inside the target command; the reward log should record dispatch status, not external command business success.
