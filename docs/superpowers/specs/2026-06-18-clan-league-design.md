# Clan League System Design

Date: 2026-06-18
Repository: SimpleClans

## Objective

Add a Clan League system to SimpleClans with two league tracks:

- Monthly league: calendar-based, resets every month, has its own configured rewards.
- Season league: created by staff with a required slug, display name, start datetime, and end datetime, with separate configured rewards.

Clans receive points through administrative commands. Points can apply to the monthly league, the active season, or both. The system must expose current standings, participants, clan point history, past league history, administrative audit data, optional automatic reward execution, and clan menu views. Multi-server deployments must use shared MySQL for league data.

## Constraints And Assumptions

- Keep the feature inside the existing SimpleClans architecture.
- Use ACF commands under the existing `/clan` root.
- Do not add new dependencies.
- Use Java 8-compatible APIs.
- Use the existing MySQL/SQLite storage infrastructure, but require MySQL for Bungee/multi-server league operation.
- Use SQL ledger rows as the source of truth. Do not store league points on `Clan`.
- Existing dirty workspace files are unrelated and must not be touched by the implementation unless explicitly needed later.
- User-facing command and menu labels should be localizable through the existing `messages_*.properties` pattern.

## Recommended Approach

Use a SQL ledger as the source of truth.

Every point change is stored as a row. Rankings are calculated from the ledger by period. This keeps audit history, corrections, historical views, and multi-server consistency straightforward.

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
- `status`: `ACTIVE` or `CLOSED`
- `closed_at`
- `closed_by`
- `rewards_executed`
- `created_at`
- `created_by`

Rules:

- Monthly periods are created automatically from the configured time zone.
- Seasons are created by command with slug, display name, start datetime, and end datetime.
- Only one season can overlap another season. This avoids ambiguity when points are added to the active season.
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
- `player_uuid`
- `player_name`
- `command`
- `status`: `SUCCESS` or `FAILED`
- `error`
- `server_name`
- `executed_at`

Rules:

- A unique key must prevent the same reward command from succeeding twice for the same period, position, clan, target, and player.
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
/clan admin liga season create <slug> <displayName> <start> <end>
```

Datetime format:

```text
yyyy-MM-dd HH:mm
```

Rules:

- `slug` is required, unique, and acts as the stable internal id.
- `displayName` is shown to players.
- `end` must be after `start`.
- Season dates are interpreted in `league.time-zone`.
- The plugin closes seasons automatically after `end`.
- Admins may close a season early with a command.

## Configuration

Add a `league` section to `config.yml`.

```yaml
league:
  enabled: true
  time-zone: America/Sao_Paulo
  server-id: ""
  require-mysql-for-bungee: true
  reward-master-server: "survival"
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

- `enabled=false` disables commands and menu actions, with a clear message.
- `time-zone` is the single source for monthly rollover, season datetime parsing, closure, and display.
- `server-id` is the explicit id for this server. If empty, the system falls back to `ProxyManager.getServerName()`.
- `reward-master-server` identifies the only server allowed to execute automatic reward commands.
- If `performance.use-bungeecord=true`, `require-mysql-for-bungee=true`, and `mysql.enable=false`, the league stays disabled and logs a warning.
- If a Bungee network has no effective server id or no `reward-master-server`, automatic reward execution is refused to avoid accidental duplication.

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

League rankings and point history use shared MySQL as the authority.

All servers may:

- add points;
- remove points;
- create seasons if the admin has permission;
- close seasons if the admin has permission;
- query rankings and history;
- open league menus.

Only the configured reward master server may execute automatic reward commands.
If a period is closed from a non-master server, the period is marked closed in the database and reward execution remains pending until the master server task or an admin retry runs it.

The effective server id is:

1. `league.server-id`, when configured.
2. `ProxyManager.getServerName()`, when available.

The current `ProxyManager.getServerName()` comes from BungeeCord plugin messaging:

- `BungeeManager` requests the `GetServer` subchannel.
- `proxy.listeners.GetServer` receives the Bungee server name and stores it in `BungeeManager`.
- This depends on Bungee being enabled and at least one online player to send the plugin message, so `league.server-id` is the safer option for reward master selection.

Reward duplicate prevention uses both:

- only the master executes commands;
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
/clan admin liga season create <slug> <displayName> <start> <end>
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
- `rewards run` retries pending or failed rewards, still only on the master server.

Permissions:

- `simpleclans.anyone.league`
- `simpleclans.admin.league`

The implementation may later split admin permission into granular children such as:

- `simpleclans.admin.league.points`
- `simpleclans.admin.league.season`
- `simpleclans.admin.league.rewards`
- `simpleclans.admin.league.audit`

## Clan Menu

Add a League item to `MainFrame`.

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

### League Storage

Implement as either:

- dedicated methods in `StorageManager`, or
- a small `LeagueStorage` helper using the existing `DBCore` connection.

The implementation should prefer the helper if it keeps `StorageManager` from growing too much, but avoid broad refactors.

New SQL should use `PreparedStatement`.

### `LeagueCommands`

New ACF command class under `commands`.

It should use existing resolvers such as `ClanInput` where possible.

### `LeagueTask`

Periodic task that:

- ensures current monthly period;
- closes expired periods;
- triggers reward execution on the master server only.

The task interval can be fixed initially, for example every 5 minutes.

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
- reward command is attempted on a non-master server;
- reward master server cannot be determined in a Bungee deployment.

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
- point ledger aggregation;
- `addpoints` and `removepoints` delta behavior;
- ranking tie-breaker by first reaching final score;
- reward target expansion for `clan`, `leaders`, and `members`;
- duplicate reward prevention behavior where practical without a live MySQL server.

Manual review should verify:

- `plugin.yml` permissions;
- `messages.properties` and `messages_pt_BR.properties` command keys;
- menu navigation from the clan main menu;
- reward log file path and content format.

## Out Of Scope For First Implementation

- Automatic point awards from kills, wars, or external events.
- External API for other plugins.
- Web dashboard.
- Editing rewards through commands.
- Cross-server synchronization through Bungee messages for league data.
- Per-clan opt-in or opt-out.
