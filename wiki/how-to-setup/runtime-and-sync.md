---
description: Runtime modes, sync.yml layout, and migration from config.yml MySQL
---

# Runtime and Sync Configuration

SimpleClans can run in three modes. All of them are selected from `sync.yml` via `instance.runtime`. MySQL connection settings for the plugin itself also live only in `sync.yml` — not in `config.yml`.

## Runtimes

| Runtime | `instance.runtime` | Purpose |
| --- | --- | --- |
| Full | `full` | Complete clan plugin with local clan storage (`StorageManager`), commands, and league participation as a node. |
| League-only | `league-only` | Global league core: periods, ranking, points API. No local clan storage. |
| Events | `events` | Events server: remote clan discovery, active-clan selection/mirrors, local chat, league core. No `StorageManager` and no writes to origin clan tables. |

## Valid runtime × league role matrix

| Runtime | Required `league.role` |
| --- | --- |
| `full` | `node` |
| `league-only` | `core` |
| `events` | `core` |

Any other combination fails startup. There is no silent fallback to another runtime.

## `sync.yml` shape

Copy and adapt the blocks below. Values shown are illustrative.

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
    runtime: full          # full | league-only | events
    server-id: survival-01
    group-id: survival

mysql:
    enable: false
    host: localhost
    port: 3306
    database: ''
    username: ''
    password: ''
    table_prefix: sc_

active-clan:
    selection-worlds: []   # worlds where /clan-selecionar is allowed (events)

clan-sources:
    survival:
        mysql:
            host: localhost
            port: 3306
            database: simpleclans_survival
            username: ''
            password: ''
            table-prefix: sc_

league:
    role: node             # node with full; core with league-only or events
    mysql:
        host: localhost
        port: 3306
        database: simpleclans_league
        username: simpleclans_league
        password: ''
        table-prefix: sc_

economy:
    group-id: "survival"
    master: false
```

### Block notes

- **`instance.runtime`** — required; must be exactly `full`, `league-only`, or `events` (case-insensitive).
- **`mysql.*`** — primary SimpleClans database for the `full` runtime. Used when local clan storage is enabled.
- **`active-clan.selection-worlds`** — allowlist of world names for the active-clan selection UI/command on `events`. Empty means no world is allowed until configured.
- **`clan-sources`** — named remote MySQL origins used by the `events` runtime to discover and materialize read-only clan mirrors. Keys (for example `survival`, `oneblock`) become the origin id in composite clan identity.
- **`league`** — global league database plus `role` (`node` or `core`). Must match the matrix above.

## Migration: `mysql.*` removed from `config.yml`

Older deployments stored MySQL under `config.yml` (`mysql.enable`, `mysql.host`, and related keys). Those keys are **removed** from `config.yml` and are **not** read as a fallback.

Operators must:

1. Copy the existing MySQL values from the old `config.yml` into `sync.yml` under `mysql:` (and into `league.mysql` / `clan-sources.*.mysql` as needed).
2. Remove any leftover `mysql:` block from `config.yml` so the file matches the shipped template.
3. Restart only after `sync.yml` is complete. Missing or invalid `instance.runtime` / MySQL settings fail startup with an actionable error — the plugin will not invent defaults from the old config path.

## Operational order

Apply changes in this order on every server that runs SimpleClans or a consumer plugin:

1. **Move configuration** — update `sync.yml` (runtime, MySQL, clan-sources, selection worlds, league role) before deploying jars.
2. **Update SimpleClans** — install the new SimpleClans jar (built for Java 25).
3. **Update consumers** — deploy updated TitansBattle and aEventos jars that depend on the SimpleClans active-clan / league APIs (no remote clan infra inside those plugins).
4. **Start with Java 25** — the JVM must be Java 25; older JDKs are unsupported for this cut.

## Operational verification

Manual smoke checklist for a Java 25 test network. Do not treat this as automated CI.

### Two origins, same tag

Configure `clan-sources` with at least `survival` and `oneblock`, each holding a clan with the **same tag** but different IDs. Then verify, in order:

1. **Restore** — persisted active-clan choice is restored by querying only the selected origin.
2. **Discovery failure** — if one configured source is unreachable, discovery is blocked (no partial arbitrary pick).
3. **`/clan-selecionar` worlds** — the command/menu works only in worlds listed under `active-clan.selection-worlds`.
4. **Close / quit / stale menu** — closing the inventory, quitting, or using an outdated menu generation does not persist a new selection.
5. **`/g` chat** — ally/clan chat is isolated by composite identity (origin + clan), not by tag alone.
6. **Friendly fire** — damage is allowed between same-tag clans from different origins; blocked between members of the same `LeagueClanRef`.
7. **Guerra (aEventos)** — join waits for active-clan resolution and only proceeds after `READY`.
8. **TitansBattle fixed group** — after a player changes active clan, an in-progress TitansBattle group keeps the originally fixed clan ref.
9. **Lock / outbox** — lock and outbox paths use the same fixed `LeagueClanRef` as the battle group.
10. **No origin writes** — on the `events` server, confirm no writes to `sc_clans`, `sc_players`, economy, homes, ranks, or relations tables of remote origins.

### Shutdown and restart

1. With an operation or menu pending, stop the server and confirm logs show no leftover threads/pools hanging.
2. Restart, confirm reconstruction from `active-clans.db`, and retest restore while an **unselected** origin is offline (selected origin still reachable).

## Clan state synchronization (full runtime)

All writes to `sc_clans` and `sc_players` on the `full` runtime go through `ClanStateService`. Legacy Pub/Sub invalidation (`sendUpdate` / `sendDelete`, `ObjectUtils`, periodic `saveModified`) is removed.

### Requirements

- MySQL and Redis must be available for multi-instance `full` servers sharing an `instance.group-id`.
- Every instance in the group runs the **same JAR** at the same time.
- Only one instance should run schema migration on first boot; then start the remaining instances.
- Confirm each instance reaches `ACTIVE` lease and the outbox has no unpublished rows before opening gameplay.

### Maintenance procedure

1. Back up MySQL and note the `instance.group-id`.
2. Stop **all** instances in the group simultaneously.
3. Deploy the new JAR to every server.
4. Start one instance, wait for schema migration and bootstrap to complete.
5. Start the remaining instances; verify `/clan admin syncstatus` shows all peers `ACTIVE`.
6. Run cross-server smoke tests (invite, promote, kick, metadata edit, KDR) before releasing players.

### Redis namespace

State events use `simpleclans:state:v3:{groupId}:*` keys and Streams. Older `simpleclans:sync` Pub/Sub keys for clan/player reload are no longer read; they may expire by TTL or be deleted during maintenance.

### `sync.method: none`

Single-instance servers still use `ClanStateService` with a local coordinator. `bungeecord` sync does not provide shared clan state consistency.
