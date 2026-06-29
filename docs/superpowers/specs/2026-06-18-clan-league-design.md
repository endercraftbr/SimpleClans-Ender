# Clan League System Design

Date: 2026-06-18
Repository: SimpleClans

## Objective

Add a Clan League system to SimpleClans with two league tracks:

- Monthly league: calendar-based, resets every month, has its own configured rewards.
- Season league: created by staff with a required slug, display name, start datetime, and end datetime, with separate configured rewards.

Clans receive points through administrative commands. Points can apply to the monthly league, the active season, or both. The system must expose current standings, participants, clan point history, past league history, administrative audit data, optional automatic reward execution, and clan menu views.

Multi-server deployments must use shared MySQL for durable plugin data and a global synchronization transport for cache invalidation, chat/message fan-out, presence, and league events. The transport may be BungeeCord plugin messaging or Redis. Redis support must allow the whole SimpleClans plugin to run in multi-instance mode with only Redis plus MySQL, without requiring BungeeCord.

## Constraints And Assumptions

- Keep the feature inside the existing SimpleClans architecture.
- Use ACF commands under the existing `/clan` root.
- Do not add new dependencies except a Java 8-compatible Redis client when Redis synchronization is implemented.
- Use Java 8-compatible APIs.
- Use the existing MySQL/SQLite storage infrastructure, but require MySQL for any multi-server operation. BungeeCord and Redis are synchronization transports only; MySQL remains the source of truth for durable clan/player/league state.
- Use SQL ledger rows as the source of truth. Do not store league points on `Clan`.
- Existing dirty workspace files are unrelated and must not be touched by the implementation unless explicitly needed later.
- User-facing command and menu labels should be localizable through the existing `messages_*.properties` pattern.
- New command words must follow the existing ACF replacement pattern: add the tokens to `SCCommandManager.SUBCOMMANDS`, add `<token>.command` entries to the message files, and use `%token` in `@Subcommand` annotations.
- Fixed config values should be exposed through `SettingsManager.ConfigField`; dynamic reward sections can be parsed directly from the Bukkit config.

## Recommended Approach

Use a SQL ledger as the source of truth.

Every point change is stored as a row. Rankings are calculated from the ledger by period. This keeps audit history, corrections, historical views, and multi-server consistency straightforward.

Use a plugin-wide sync layer for multi-instance behavior. Redis should implement the existing cross-instance responsibilities behind `ProxyManager`; league-specific sync events should be additional event types on that same transport, not a separate league-only mechanism.

Rejected alternatives:

- Materialized totals plus ledger: faster reads, but higher risk of totals drifting from history.
- Fields on `Clan` plus snapshots: smaller initial patch, but weak for audit, history, and multi-server correctness.

## Data Model

### `league_periods`

Represents a monthly league period or a season.

Fields:

- `id`
- `type`: `MONTHLY` or `SEASON`
- `slug`: unique stable identifier
  - monthly example: `monthly-2026-06`
  - season example: `verao-2026`
- `display_name`
- `starts_at`
- `ends_at`
- `status`: `SCHEDULED`, `ACTIVE`, or `CLOSED`
- `closed_at`
- `closed_by`
- `rewards_executed`
- `created_at`
- `created_by`

Rules:

- Monthly periods are created automatically from the configured time zone and are immediately `ACTIVE` for the current month.
- Seasons are created by command with slug, display name, start datetime, and end datetime. A future season starts as `SCHEDULED`; a season whose start is now or in the past starts as `ACTIVE` if its end is still in the future.
- Only one season can overlap another season. This avoids ambiguity when points are added to the active season.
- Only one `ACTIVE` season can receive points at a time. Scheduled seasons are ignored until `starts_at`.
- Historical periods remain queryable after closure.
- `rewards_executed` is true only after all configured reward commands for that period have either succeeded or there were no commands to run.

### `league_point_entries`

Immutable point ledger.

Fields:

- `id`
- `period_id`
- `clan_tag`
- `clan_name_snapshot`
- `points_delta`
- `reason`
- `operation`: `ADD` or `REMOVE`
- `created_at`
- `created_by`
- `server_name`

Rules:

- `addpoints` writes positive `points_delta`.
- `removepoints` writes negative `points_delta`.
- Public history displays date, points, and reason.
- Admin audit additionally displays author, server, entry id, and operation.
- A clan becomes a participant in a period when its first point entry is written for that period.
- If a clan is later deleted or renamed, historical views use the stored snapshots.

### `league_reward_runs`

Audit and duplicate protection for reward delivery.

Fields:

- `id`
- `period_id`
- `position`
- `clan_tag`
- `target`
- `recipient_key`
- `player_uuid`
- `player_name`
- `command`
- `status`: `SUCCESS` or `FAILED`
- `success_key`
- `error`
- `server_name`
- `executed_at`

Rules:

- `recipient_key` is non-null and identifies the reward recipient. Use `clan:<clan_tag>` for `target=clan` and `player:<uuid>` for player-targeted rewards.
- `success_key` is nullable and deterministic for successful runs, for example `period|position|clan|target|recipient|command`. A unique index on `success_key` prevents duplicate successful execution while still allowing multiple failed attempts with `success_key = NULL`.
- Failed rows may be retried by admin command.

## Ranking Rules

Rankings are calculated from `league_point_entries` grouped by `period_id` and `clan_tag`.

Ordering:

1. Higher total points first.
2. If tied, the clan that reached its final total earlier wins the tie.
3. If still tied, order by clan tag for deterministic output.

The tie-breaker must be derived from ledger history for the period, not from local cache.

## Period Lifecycle

### Monthly League

- The plugin guarantees the current monthly period exists.
- The period slug uses the configured league time zone, for example `monthly-2026-06`.
- At month rollover, expired monthly periods are closed and archived.
- Configured monthly rewards are executed after closure if automatic execution is enabled and this server is allowed to execute rewards.

### Season League

Create command:

```text
/clan admin liga season create <slug> <start> <end> <displayName>
```

Datetime format:

```text
yyyy-MM-dd'T'HH:mm
```

Rules:

- `slug` is required, unique, and acts as the stable internal id.
- `displayName` is shown to players and is the trailing command argument, so it may contain spaces.
- `end` must be after `start`.
- Season dates are interpreted in `league.time-zone`.
- The task promotes `SCHEDULED` seasons to `ACTIVE` once `starts_at` is reached.
- The plugin closes seasons automatically after `end`.
- Admins may close a season early with a command.

## Configuration

Add one local `sync.yml` file for multi-instance synchronization and per-instance identity. Keep the league gameplay settings in `config.yml`.

```yaml
sync:
  method: redis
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

`config.yml` keeps league gameplay settings:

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

Rules:

- `sync.yml` is local to each instance and is the single file for sync transport, local server identity, and league reward-master selection.
- `sync.method` accepts `bungeecord`, `redis`, or `none`.
- `sync.method=bungeecord` uses the existing BungeeCord plugin messaging path.
- `sync.method=redis` uses Redis for plugin-wide pub/sub and presence. It does not require BungeeCord, but still requires shared MySQL for durable state.
- `sync.method=none` is valid only for single-server deployments.
- If `sync.require-mysql=true`, `sync.method` is not `none`, and `mysql.enable=false`, multi-instance sync stays disabled and logs a warning.
- If `sync.method=redis` and `sync.redis.uri` is empty, multi-instance sync stays disabled and logs a warning.
- If Redis is reachable during startup but disconnects later, durable writes still use MySQL and sync status becomes degraded until reconnect succeeds.
- `config.yml` remains copyable across instances because it keeps only shared gameplay settings. `sync.yml` is the per-instance file and may differ by server.
- `league.enabled=false` disables league commands and menu actions, with a clear message.
- `league.time-zone` is the single source for monthly rollover, season datetime parsing, closure, and display.
- `league.auto-rewards=false` keeps period closure automatic but leaves reward execution pending until `/clan admin liga rewards run <periodo>`.
- `instance.server-id` is the explicit id for this server and is used for sync routing, Redis presence keys, reward logs, and audit rows. It is required for any multi-instance mode.
- Redis sync must not depend on `ProxyManager.getServerName()` or on an online player to discover the server id.
- `league.reward-master=true` identifies the only instance allowed to execute automatic reward commands.
- Exactly one instance in a multi-server network should have `league.reward-master=true`, regardless of whether sync uses BungeeCord or Redis.
- If `league.auto-rewards=true` and no instance has `league.reward-master=true`, period closure still happens but reward execution remains pending until an admin retry runs on a master instance.
- If more than one instance has `league.reward-master=true`, duplicate successful execution is still blocked by `league_reward_runs.success_key`, but this is a configuration error and must log a warning.

## Rewards

Rewards are configured in `config.yml` only.

Reward target values:

- `clan`: execute each command once per winning clan.
- `leaders`: execute each command once per current leader of the winning clan.
- `members`: execute each command once per current member of the winning clan.

Placeholders:

- `%period_slug%`
- `%period_name%`
- `%period_type%`
- `%position%`
- `%points%`
- `%clan_tag%`
- `%clan_name%`
- `%player%`
- `%player_uuid%`

Execution rules:

- Commands run from the console.
- Reward descriptions are always shown in commands and menus.
- Empty command lists mean the reward is informational only.
- Reward failure does not reopen or invalidate a closed ranking.
- Failed reward runs can be retried by admin command.

## Multi-Server Behavior

SimpleClans multi-instance behavior uses shared MySQL as the authority for durable state. Sync transports notify other instances that state changed and deliver transient messages. Receivers should reload durable clan, player, and league state from MySQL instead of treating sync payloads as authoritative data.

The global sync layer must cover the current `ProxyManager` responsibilities:

- clan create/update/delete cache invalidation;
- clan player create/update/delete cache invalidation;
- clan chat and ally chat fan-out across instances;
- server broadcast fan-out;
- private message delivery to players connected to another instance;
- online-player presence for `ProxyManager.isOnline`;
- effective server id for server-specific behavior such as clan homes;
- league period, point, and reward-run invalidation.

With `sync.method=redis`, all of the above must work without BungeeCord or a proxy plugin-message channel.

All servers may:

- add points;
- remove points;
- create seasons if the admin has permission;
- close seasons if the admin has permission;
- query rankings and history;
- open league menus.

Only an instance with local `league.reward-master=true` may execute automatic reward commands.
If a period is closed from a non-master instance, the period is marked closed in the database and reward execution remains pending until a master instance task or an admin retry runs it.

The effective server id is always `sync.yml` field `instance.server-id`.

The current `ProxyManager.getServerName()` comes from BungeeCord plugin messaging and depends on Bungee plus at least one online player to send the plugin message. The multi-instance implementation must not use that as the effective server id; `sync.yml` is the required identity source for logs, routing, and reward master selection.

Redis synchronization:

- is selected with `sync.method=redis`;
- uses `sync.redis.uri` for the Redis connection;
- publishes and subscribes on `sync.redis.channel`;
- stores short-lived online-player presence under `sync.redis.presence-prefix`;
- must include the effective `server-id` in each pub/sub message so receivers can ignore events from their own instance;
- must use versioned messages, starting with `v1`, to keep future changes compatible;
- should publish compact invalidation events for durable state, such as `CLAN_CHANGED`, `CLAN_DELETED`, `CLANPLAYER_CHANGED`, `CLANPLAYER_DELETED`, `LEAGUE_PERIOD_CHANGED`, `LEAGUE_POINTS_CHANGED`, and `LEAGUE_REWARD_RUN_CHANGED`;
- may publish full payloads for transient delivery, such as `CHAT_MESSAGE`, `BROADCAST_MESSAGE`, and `PRIVATE_MESSAGE`, because those are not durable database state;
- should reload affected durable records from MySQL after receiving an invalidation event.

Redis presence:

- Each instance writes presence entries for its online players using a TTL.
- Presence is refreshed on a fixed interval and updated immediately on player join/quit where practical.
- `ProxyManager.isOnline(playerName)` checks the local Bukkit player list first, then Redis presence.
- If Redis is degraded, cross-instance online checks may be stale or unavailable, but local checks must continue to work.

Redis is not a replacement for MySQL. If Redis is unavailable while configured, durable writes still use MySQL and sync status becomes degraded. The plugin must log sync degradation clearly and expose it in admin status output. Command and menu reads should query MySQL or use short-lived cache invalidated by sync events so stale cross-instance state is minimized.

Reward duplicate prevention uses both:

- only a local master instance executes commands;
- `league_reward_runs` has a unique success key.

## Reward Logs

When rewards are attempted, the system writes logs according to `league.reward-log`.

Console log:

- period slug and display name;
- position;
- clan tag/name;
- target;
- player, when applicable;
- command;
- status.

File log:

- directory: `plugins/SimpleClans/league-rewards/`
- file: `<period-slug>.txt`
- line fields:
  - timestamp;
  - server id;
  - period;
  - position;
  - clan;
  - target;
  - player, when applicable;
  - command;
  - status;
  - summarized error, when applicable.

## Commands

All commands stay under `/clan liga` and `/clan admin liga`.

### Public Commands

```text
/clan liga
/clan liga ranking [mensal|temporada] [periodo]
/clan liga clan <clan> [mensal|temporada] [periodo]
/clan liga historico [mensal|temporada]
/clan liga premios [mensal|temporada] [periodo]
```

Behavior:

- `/clan liga` shows the current monthly league and active season summary.
- `ranking` shows standings for current or historical periods.
- `clan` shows clan total, position, and public point history.
- `historico` lists closed periods.
- `premios` shows configured rewards and winners for closed periods.

### Admin Commands

```text
/clan admin liga season create <slug> <start> <end> <displayName>
/clan admin liga season close <slug>
/clan admin liga addpoints <clan> <points> <scope> <reason>
/clan admin liga removepoints <clan> <points> <scope> <reason>
/clan admin liga entries <clan> [periodo]
/clan admin liga rewards run <periodo>
/clan admin liga rewards status <periodo>
/clan admin liga reload
```

Scope values:

- `mensal`
- `temporada`
- `ambos`

Rules:

- `addpoints` only accepts positive points.
- `removepoints` only accepts positive points and stores a negative ledger delta.
- `reason` is required.
- `ambos` applies to the current monthly period and active season.
- If no active season exists, `temporada` and `ambos` fail with a clear message.
- `entries` exposes full audit data.
- `rewards run` retries pending or failed rewards, still only on an instance with local `league.reward-master=true`.

Permissions:

- `simpleclans.anyone.league`
- `simpleclans.admin.league`

The implementation may later split admin permission into granular children such as:

- `simpleclans.admin.league.points`
- `simpleclans.admin.league.season`
- `simpleclans.admin.league.rewards`
- `simpleclans.admin.league.audit`

Command integration rules:

- `LeagueCommands` should use `@CommandAlias("%clan")` and localized subcommands, for example `@Subcommand("%liga ...")`.
- Add at least these command tokens to `SCCommandManager.SUBCOMMANDS`: `liga`, `ranking`, `mensal`, `temporada`, `historico`, `premios`, `season`, `close`, `addpoints`, `removepoints`, `entries`, `rewards`, and `run`.
- Add command descriptions through the existing `command.description.*` message key style.
- Use `ClanInput` for clan arguments and `@Single` or a trailing string argument for free-text fields such as `reason` and `displayName`.

## Clan Menu

Add a League item to `MainFrame`.

Use slot `2` in `MainFrame` unless later code changes make that slot unavailable. Current slots `0`, `1`, `3`, `4`, `5`, `6`, `7`, and `8` are already used by existing menu items.

New frames:

- `LeagueFrame`
- `LeagueRankingFrame`
- `LeagueClanDetailsFrame`
- `LeagueHistoryFrame`

### `LeagueFrame`

Shows:

- current monthly league;
- active season, if present;
- history button;
- ranking/participants button.

Each period item shows:

- display name;
- date range;
- status;
- total participants;
- top 3 summary when available.

### `LeagueRankingFrame`

Paginates participating clans for a selected period.

Each clan item shows:

- position;
- clan tag/name;
- points;
- tie-breaker timestamp or readable tie-breaker hint;
- period name.

Clicking a clan opens the league details frame for that clan and period.

### `LeagueClanDetailsFrame`

Shows:

- total points;
- position;
- paginated point history.

Public view shows:

- date;
- points;
- reason.

Admin audit view additionally shows:

- author;
- server;
- entry id;
- operation.

### `LeagueHistoryFrame`

Shows closed monthly and season periods.

Clicking a period opens final standings. Reward descriptions and winners are visible for closed periods.

The menu is read-only for league data. Risky operations remain command-only.

## Architecture

### `LeagueManager`

Responsibilities:

- ensure current monthly period;
- create and close seasons;
- add and remove points;
- query rankings;
- query point history;
- execute rewards;
- expose status to commands and GUI.

Lifecycle:

- `SimpleClans` owns a `LeagueManager` field and getter.
- Instantiate it after `StorageManager` is available and before `SCCommandManager` registers commands.
- Register `LeagueManager` as an ACF dependency in `SCCommandManager.registerDependencies()`.
- Start `LeagueTask` from `SimpleClans.startTasks()` only when the effective league configuration is enabled.
- On `/clan admin reload`, reload league settings and refresh period state without replacing the database connection.

### League Storage

Implement as either:

- dedicated methods in `StorageManager`, or
- a small `LeagueStorage` helper backed by `StorageManager`.

The implementation should prefer a helper because `StorageManager` is already large, but avoid broad refactors. If a helper is used, add only narrow accessors needed for table names and database access, such as a prefixed table-name method and access to the active connection or `DBCore`.

New SQL should use `PreparedStatement`.

Table creation rules:

- Create league tables during startup for both MySQL and SQLite, using dialect-safe DDL for auto-increment columns and indexes.
- Existing table prefix behavior must apply to all league tables.
- Multi-server operation still requires MySQL when `sync.method` is `bungeecord` or `redis`; SQLite remains acceptable for single-server development and tests.

### Plugin Multi-Instance Sync

Add Redis as a plugin-wide synchronization transport, not as a league-only transport.

Recommended approach:

- Keep `ProxyManager` as the main facade for cross-instance behavior.
- Keep the current Bungee implementation available as the `bungeecord` transport.
- Add `RedisManager implements ProxyManager` for Redis-backed multi-instance mode.
- Add a no-op/local implementation for `sync.method=none` if needed to avoid Bungee-specific empty behavior leaking into single-server mode.
- Select the implementation during `SimpleClans.onEnable()` from `sync.method`.
- Do not require BungeeCord registration when Redis is selected.
- Load `sync.yml` before creating the `ProxyManager`.
- Start Redis subscription only after `StorageManager` has loaded initial data, so incoming invalidations can safely reload from MySQL.

Redis-backed `ProxyManager` responsibilities:

- `getServerName()` returns the local `instance.server-id`.
- `isOnline(playerName)` checks local players and Redis presence.
- `sendMessage(SCMessage)` publishes chat messages for other instances.
- `sendMessage(String target, String message)` sends local messages immediately and publishes broadcast/private message events when the target is remote or `ALL`.
- `sendUpdate(Clan)` publishes a clan invalidation event only after the updated clan row is durable in MySQL.
- `sendUpdate(ClanPlayer)` publishes a clan-player invalidation event only after the updated player row is durable in MySQL.
- `sendDelete(Clan)` and `sendDelete(ClanPlayer)` publish delete invalidation events only after the delete succeeds in MySQL.

Redis event envelope:

- `version`
- `type`
- `source_server_id`
- `event_id`
- `created_at`
- `clan_tag`, when applicable
- `player_uuid`, when applicable
- `player_name`, when applicable
- `period_id` or `period_slug`, when applicable
- `payload`, only for transient chat/message events

Redis implementation rules:

- Use one publisher path and one subscriber task.
- Subscribe asynchronously, but apply Bukkit-facing changes on the primary thread when needed.
- Ignore messages whose `source_server_id` equals the local effective server id.
- Log connection loss and reconnect attempts using `sync.redis.reconnect-seconds`.
- Refresh local online-player presence at `sync.redis.presence-refresh-seconds` and write keys with `sync.redis.presence-ttl-seconds`.
- For durable update/delete events, reload or remove the affected object from the local in-memory managers using MySQL as the canonical source.
- Do not publish durable invalidation events before MySQL contains the new state. If `performance.save-periodically=true`, either persist multi-instance-visible changes immediately or publish the invalidation from the save flush path after the batch succeeds.
- For transient chat/message events, deliver from the Redis payload and do not write those messages to MySQL.
- Do not execute rewards directly from Redis messages; Redis only triggers reload/retry checks, and reward execution still obeys local `league.reward-master=true`.

### `LeagueCommands`

New ACF command class under `commands`.

It should use existing resolvers such as `ClanInput` where possible.

### `LeagueTask`

Periodic task that:

- ensures current monthly period;
- closes expired periods;
- triggers reward execution only when local `league.reward-master=true`.

The task interval can be fixed initially, for example every 5 minutes.

Reward command dispatch must run on the Bukkit primary thread. If ledger queries or reward expansion run asynchronously, switch back to the primary thread before executing console commands.

## Error Handling

Commands fail with clear messages when:

- league is disabled;
- MySQL is required but not enabled;
- clan does not exist;
- points are less than or equal to zero;
- reason is empty;
- scope requires a season but no active season exists;
- season slug is invalid or already used;
- season dates are invalid;
- season overlaps another season;
- automatic reward command is attempted on a non-master instance;
- local instance configuration is missing or invalid when automatic rewards are enabled in a multi-server deployment;
- `sync.method=redis` but Redis URI is empty;
- `sync.method` is not `none` but `instance.server-id` is missing.

Reward execution failure:

- logs the failure;
- records `FAILED` in `league_reward_runs`;
- keeps the period closed;
- allows retry by admin command.

## Validation Plan

Final implementation should be validated with:

```text
.\mvnw.cmd test
```

Focused tests should cover:

- monthly period slug/date calculation using `league.time-zone`;
- season creation validation;
- scheduled-to-active season transition;
- parsing season create arguments with ISO datetime and trailing display name;
- point ledger aggregation;
- `addpoints` and `removepoints` delta behavior;
- ranking tie-breaker by first reaching final score;
- reward target expansion for `clan`, `leaders`, and `members`;
- duplicate reward prevention behavior, including clan rewards where `player_uuid` is null;
- league disabled behavior when multi-instance mode requires MySQL but MySQL is off;
- sync transport selection for `bungeecord`, `redis`, and `none`;
- Redis sync event serialization, self-event ignore behavior, and affected-state reload routing without requiring a live Redis server;
- Redis-backed `ProxyManager` behavior for clan update/delete, clan-player update/delete, chat fan-out, broadcast/private message delivery, and presence lookup.

Manual review should verify:

- `plugin.yml` permissions;
- `messages.properties` and `messages_pt_BR.properties` command keys;
- menu navigation from the clan main menu;
- reward log file path and content format.
- Redis connection settings, reconnect logging, presence TTL behavior, and admin status output when Redis sync is configured.

## Out Of Scope For First Implementation

- Automatic point awards from kills, wars, or external events.
- External API for other plugins.
- Web dashboard.
- Editing rewards through commands.
- Replacing MySQL with Redis as durable storage.
- Removing BungeeCord sync support.
- Per-clan opt-in or opt-out.
