# Discord Clan Threads Design

Date: 2026-07-02

## Objective

Replace the existing DiscordSRV-backed SimpleClans Discord integration with an EnderVelocity-owned Discord integration that creates one private Discord thread per clan inside a configured parent channel, keeps the thread membership aligned with current linked clan members, archives the thread when the clan is disbanded, and preserves bidirectional clan chat.

## Constraints And Assumptions

- EnderVelocity owns Discord access through its existing JDA bootstrap (`JDAManager.jda`).
- EnderVelocity owns Discord identity through `ec_discord_links`.
- SimpleClans remains the source of truth for clans, clan members, and clan chat.
- SimpleClans must not gain a new direct JDA bot runtime.
- The change should be surgical and preserve existing SimpleClans architecture where possible.
- Redis is the real-time transport between SimpleClans and EnderVelocity.
- Startup/reload reconciliation is required so missed Redis events do not permanently desync Discord threads.
- Thread members are all current clan members with a linked Discord account. Leaders do not get special handling in this version.

## Recommended Approach

Use Redis event-driven synchronization plus EnderVelocity startup reconciliation.

SimpleClans publishes clan, member, and chat events. EnderVelocity consumes those events, resolves Discord users through `ec_discord_links`, and applies Discord thread changes through JDA. On startup or module reload, EnderVelocity reads SimpleClans clan/member tables and `ec_discord_links` to repair missing threads, stale thread members, and missed events.

Alternatives rejected:

- Periodic database polling only: simpler, but weak for bidirectional chat and slower to react.
- JDA inside SimpleClans: duplicates Discord ownership, adds a heavy dependency to the Java 8 Paper plugin, and bypasses the existing EnderVelocity DiscordLink system.

## SimpleClans Responsibilities

SimpleClans should stop using DiscordSRV for clan Discord behavior and instead publish Discord thread events over Redis.

Events to publish:

- `CLAN_THREAD_SYNC`: clan or member state changed and EnderVelocity should reconcile that clan thread.
- `CLAN_THREAD_ARCHIVE`: clan was disbanded and EnderVelocity should archive the thread.
- `CLAN_THREAD_CHAT`: clan chat message should cross the SimpleClans/Discord boundary.

Relevant SimpleClans triggers:

- `CreateClanEvent`: publish sync.
- `DisbandClanEvent`: publish archive.
- `PlayerJoinedClanEvent`: publish sync.
- `PlayerKickedClanEvent`: publish sync.
- promote/demote/trust changes: do not publish Discord thread sync in this version, because leaders and trust status do not affect Discord access.
- tag rename/change: when the old tag is available, publish a rename/sync event that lets EnderVelocity update the stored mapping and rename the thread to `clan-<new-tag>`. If only the new tag is available, publish sync for the new tag; EnderVelocity reconciliation must create or reuse the new mapping and archive mappings whose clan tag no longer exists.
- clan chat from Minecraft: publish chat to EnderVelocity.
- clan chat from Discord: receive Redis chat and call the existing `ChatManager.processChat(DISCORD, CLAN, clanPlayer, message)` path.

SimpleClans should keep all Minecraft-side chat formatting and receiver behavior authoritative.

## EnderVelocity Responsibilities

Create a new module, for example `ClanThreadDiscordModule`, registered after database, Redis, JDA, and DiscordLink are available.

The module should:

- Read config for `enabled`, `guild-id`, `parent-channel-id`, Redis channel, and reconciliation behavior.
- Subscribe to SimpleClans Redis events.
- Resolve clans and members from SimpleClans storage tables.
- Resolve linked Discord IDs from `ec_discord_links`.
- Create or find one private thread per clan under the configured parent Discord channel.
- Store thread mappings in EnderVelocity storage.
- Add linked current clan members to the thread.
- Remove linked users who are no longer current clan members.
- Archive the thread when the clan is disbanded.
- Listen to Discord messages inside managed clan threads.
- Publish valid Discord thread messages back to SimpleClans clan chat through Redis.

## Persistence

Add an EnderVelocity-owned table such as:

```sql
CREATE TABLE IF NOT EXISTS ec_clan_threads (
    clan_tag VARCHAR(32) NOT NULL PRIMARY KEY,
    thread_id VARCHAR(32) NOT NULL,
    parent_channel_id VARCHAR(32) NOT NULL,
    archived BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
```

The thread mapping avoids depending on Discord thread names for lookup and keeps archived history traceable.

## Thread Rules

- Thread name: `clan-<tag>`.
- Create a thread automatically when the clan has at least one linked Discord member.
- Do not create a thread for clans with no linked members.
- If an existing clan later has no linked members, keep the thread but do not add anyone.
- Archive the thread only when the clan is disbanded.
- If a thread mapping exists but the Discord thread is missing, create a replacement and update the mapping.
- If the configured parent channel is missing, log a warning and skip Discord operations.

## Member Rules

- Add every current clan member whose `minecraft_uuid` exists in `ec_discord_links`.
- Remove linked Discord users who are no longer members of the clan.
- If a player links or unlinks in EnderVelocity, reprocess the clan for that Minecraft UUID when it can be resolved.
- Do not add leader roles or special leader permissions in this version.
- Ignore unlinked clan members until they link.

## Chat Rules

Minecraft to Discord:

- Clan chat messages from SimpleClans publish a Redis `CLAN_THREAD_CHAT` event.
- EnderVelocity sends the provided message text to the clan thread.
- SimpleClans owns Minecraft-to-Discord formatting before publishing the event, using the configured Discord chat format.

Discord to Minecraft:

- Ignore bot messages.
- Accept messages only from managed clan threads.
- Resolve the Discord author to a linked Minecraft account.
- Confirm that the linked Minecraft account belongs to the clan represented by the thread.
- Publish valid messages to SimpleClans over Redis.
- SimpleClans routes them through `ChatManager.processChat(DISCORD, CLAN, ...)`.
- If the author is not linked or no longer belongs to that clan, ignore the message and rely on the next sync to remove stale access.

## Error Handling

- If JDA is unavailable, do not start the module; log a clear warning.
- If Redis is unavailable, real-time sync and chat bridge are unavailable until Redis returns or the module restarts.
- If the database is unavailable, fail softly with logs and do not block unrelated EnderVelocity features.
- Use the existing `DiscordApiQueue` style for bulk member synchronization to avoid Discord rate-limit bursts.
- Discord API failures should log clan tag, thread id if known, and operation name.

## Configuration

Add EnderVelocity config under `discord.yml`, for example:

```yaml
clan-threads:
  enabled: false
  guild-id: '873654816491044864'
  parent-channel-id: ''
  redis-channel: 'simpleclans:sync'
  reconcile-on-startup: true
```

SimpleClans should reuse `sync.yml` Redis settings and should not need Discord token, guild id, or channel id.

## Validation

Automated:

- Unit test Redis event encoding/decoding for the new event types.
- Unit test member resolution from clan members plus `ec_discord_links`.
- Unit test thread service behavior with fake or mocked Discord/JDA boundaries: create, archive, add members, remove members, reject unlinked Discord messages.

Build:

- Run focused SimpleClans Maven tests/build after SimpleClans changes.
- Run focused EnderVelocity Maven tests/build after EnderVelocity changes.

Manual:

- Create a clan with one linked member and confirm a private `clan-<tag>` thread appears in the configured channel.
- Add a linked member and confirm they are added to the thread.
- Remove a member and confirm they are removed from the thread.
- Send Minecraft clan chat and confirm it appears in the thread.
- Send a Discord thread message and confirm it appears in Minecraft clan chat.
- Disband the clan and confirm the thread is archived.
- Restart EnderVelocity and confirm reconciliation repairs any missing/stale thread state.

## Out Of Scope

- Leader-specific Discord roles or permissions.
- Public clan channels.
- Full migration/import of old DiscordSRV-created channels.
- Rich Discord embeds for clan events.
- Direct Discord token/JDA ownership inside SimpleClans.
