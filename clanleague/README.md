# ClanLeague

Separate plugin for global clan league scoring. SimpleClans nodes consume the public API for menus and optional convenience commands.

## Deploy roles

### Core server

- Install `ClanLeague.jar` with MySQL configured in `plugins/ClanLeague/config.yml`.
- Set `league.role: core`.
- ClanLeague owns the global schema (`league_periods`, `league_point_entries`).
- SimpleClans is optional on core; league administration uses `/liga` commands from ClanLeague.

### Node server

- Install both `ClanLeague.jar` and `SimpleClans.jar`.
- Set `league.role: node` in ClanLeague config.
- Set `instance.group-id` in SimpleClans `sync.yml` to the local clan group (for example `survival`).
- ClanLeague connects to the shared MySQL schema but does not create tables on nodes.
- SimpleClans soft-depends on ClanLeague and exposes league menus when services are available.

## Manual verification checklist

1. Core alone starts and creates the league schema.
2. Node without schema keeps clans working while league stays unavailable.
3. Identical clan tags in different `group-id` values do not merge standings.
4. League menus work on nodes; core can run without SimpleClans.

## Build

```bash
mvn -f clanleague/pom.xml install
mvn test
```

CI builds ClanLeague first (`install`), then SimpleClans.
