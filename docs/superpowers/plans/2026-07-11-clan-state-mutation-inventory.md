# Clan State Mutation Inventory

Generated: 2026-07-11  
Scope: all direct writes to `sc_clans` / `sc_players` and legacy sync publish paths in `src/main/java/net/sacredlabyrinth/phaed/simpleclans`.

**Legend**

| Column | Meaning |
|--------|---------|
| Aggregate | `CLAN`, `PLAYER`, or `BOTH` when a single user action touches both |
| Target mutation | Planned `ClanStateService` operation (Task 10+) |
| Coverage test | Planned consistency/regression test class |

**Status:** all entries are **legacy** until migrated in later plan tasks.

---

## StorageManager (authoritative JDBC today)

| Line | Method / call | Aggregate | Effects | Target mutation | Coverage test |
|------|---------------|-----------|---------|-----------------|----------------|
| 815-822 | `insertClan` | CLAN | Creates clan row | `createClan` | `ClanMetadataConsistencyTest` |
| 895-917 | `updateClan` | CLAN | Updates clan metadata + `sendUpdate` | `updateClan` | `ClanMetadataConsistencyTest` |
| 953-957 | `deleteClan` | CLAN | Deletes clan row + `sendDelete` | `disbandClan` | `ClanMembershipConsistencyTest` |
| 964-974 | `insertClanPlayer` | PLAYER | Inserts player row + `sendUpdate` | `updatePlayer` / join flow | `PlayerStateConsistencyTest` |
| 995-1020 | `updateClanPlayer` | PLAYER | Profile write + optional membership bump | `updatePlayer` | `PlayerStateConsistencyTest` |
| 1015-1020 | `updateClanPlayerMembership` | BOTH | Membership columns + version bump + sync | `addMember` / `removeMember` / rank ops | `ClanMembershipConsistencyTest` |
| 1080-1085 | `deleteClanPlayer` | PLAYER | Deletes row + `sendDelete` | `removeMember` / profile delete | `PlayerStateConsistencyTest` |
| 1467-1484 | `saveModified` batch | BOTH | Periodic flush + `sendUpdate` | outbox-only (removed Task 13) | `PlayerStateConsistencyTest` |

---

## Clan.java (domain + inline persistence)

| Line | Method / call | Aggregate | Effects | Target mutation | Coverage test |
|------|---------------|-----------|---------|-----------------|----------------|
| 229 | `updateClan(this)` | CLAN | Metadata persist | `updateClan` | `ClanMetadataConsistencyTest` |
| 468 | `sendUpdate(this)` | CLAN | Legacy pub/sub only | removed Task 17 | `NoLegacyStateSyncTest` |
| 698,726,735 | `updateClan` | CLAN | Metadata / last_used | `updateClan` | `ClanMetadataConsistencyTest` |
| 1212-1226 | `addPlayerToClan` | BOTH | Memory + membership persist | `addMember` | `ClanMembershipConsistencyTest` |
| 1241-1271 | `removePlayerFromClan` | BOTH | Memory + membership persist | `removeMember` | `ClanMembershipConsistencyTest` |
| 1270-1298 | `promote` / trust paths | BOTH | Leader/trust persist | `promote` / `setTrusted` | `ClanMembershipConsistencyTest` |
| 1295-1321 | `demote` | BOTH | Leadership persist | `demote` | `ClanMembershipConsistencyTest` |
| 1339-1382 | ally/rival add/remove | CLAN | Packed allies/rivals | `updateClan` (multi-clan txn) | `ClanMetadataConsistencyTest` |
| 1392 | generic metadata | CLAN | Flags/settings | `updateClan` | `ClanMetadataConsistencyTest` |
| 1495-1497 | disband cleanup | BOTH | Member + clan writes | `disbandClan` | `ClanMembershipConsistencyTest` |
| 1661 | member persist | BOTH | Membership | `addMember`/`removeMember` | `ClanMembershipConsistencyTest` |
| 1736,1753,1823 | metadata saves | CLAN | BB/home/ranks/etc. | `updateClan` | `ClanMetadataConsistencyTest` |
| 1955 | membership persist | BOTH | Roster change | membership mutations | `ClanMembershipConsistencyTest` |

---

## ClanPlayer.java

| Line | Method / call | Aggregate | Effects | Target mutation | Coverage test |
|------|---------------|-----------|---------|-----------------|----------------|
| 793,803,823 | `updateClanPlayer(this)` | PLAYER | KDR/profile/locale | `updatePlayer` | `PlayerStateConsistencyTest` |
| 866 | `setRank` | BOTH | Rank in flags + membership write at caller | `assignRank` | `ClanMembershipConsistencyTest` |

---

## ClanManager.java

| Line | Method / call | Aggregate | Effects | Target mutation | Coverage test |
|------|---------------|-----------|---------|-----------------|----------------|
| 170-174 | `createClan` | BOTH | Insert clan + add leader | `createClan` | `ClanMembershipConsistencyTest` |
| 174 | `updateClanPlayerMembership` | BOTH | Initial leader row | `createClan` | `ClanMembershipConsistencyTest` |
| 190 | `updateClanPlayer` | PLAYER | Profile sync | `updatePlayer` | `PlayerStateConsistencyTest` |
| 199 | `removePlayerFromClan` path | BOTH | Kick from memory + DB | `removeMember` | `ClanMembershipConsistencyTest` |
| 619,625 | invite accept helpers | BOTH | Join + clan touch | `addMember` | `ClanMembershipConsistencyTest` |
| 657-658 | roster reconcile | BOTH | Membership + clan | `addMember`/`removeMember` | `ClanMembershipConsistencyTest` |
| 1326,1330 | player refresh | PLAYER | Profile | `updatePlayer` | `PlayerStateConsistencyTest` |

---

## Commands

### ClanCommands.java
| Line | Call | Aggregate | Target | Test |
|------|------|-----------|--------|------|
| 128,296,305,325 | `updateClan` | CLAN | `updateClan` | `ClanMetadataConsistencyTest` |
| 446,457 | `removePlayerFromClan` | BOTH | `removeMember` | `ClanMembershipConsistencyTest` |

### LeaderCommands.java
| Line | Call | Aggregate | Target | Test |
|------|------|-----------|--------|------|
| 68 | `demote` | BOTH | `demote` | `ClanMembershipConsistencyTest` |
| 134 | `promote` | BOTH | `promote` | `ClanMembershipConsistencyTest` |
| 196-197 | `setTrusted` + membership write | BOTH | `setTrusted` | `ClanMembershipConsistencyTest` |
| 221-222 | untrust + membership write | BOTH | `setTrusted` | `ClanMembershipConsistencyTest` |
| 255 | `updateClan` | CLAN | `updateClan` | `ClanMetadataConsistencyTest` |

### RankCommand.java
| Line | Call | Aggregate | Target | Test |
|------|------|-----------|--------|------|
| 60,77 | `updateClanPlayerMembership` | BOTH | `assignRank` | `ClanMembershipConsistencyTest` |
| 101,137,196,211 | `updateClan` | CLAN | rank definition changes | `ClanMetadataConsistencyTest` |

### BbCommand (clan + staff)
| File | Call | Aggregate | Target | Test |
|------|------|-----------|--------|------|
| clan/BbCommand:54, staff/BbCommand:54 | `updateClan` | CLAN | BB append | `ClanMetadataConsistencyTest` |

### GeneralCommands.java
| Line | Call | Aggregate | Target | Test |
|------|------|-----------|--------|------|
| 74,161,170 | `updateClanPlayer` | PLAYER | profile/locale/prefs | `PlayerStateConsistencyTest` |

### AllyChatCommand.java
| Line | Call | Aggregate | Target | Test |
|------|------|-----------|--------|------|
| 43,51 | `updateClanPlayer` | PLAYER | chat mute flags | `PlayerStateConsistencyTest` |

### StaffCommands.java
| Line | Call | Aggregate | Target | Test |
|------|------|-----------|--------|------|
| 74,81 | clan transfer | BOTH | `addMember`+`removeMember` | `ClanMembershipConsistencyTest` |
| 276 | kick | BOTH | `removeMember` | `ClanMembershipConsistencyTest` |
| 327,348 | promote/demote | BOTH | staff overrides | `ClanMembershipConsistencyTest` |
| 400 | `updateClan` | CLAN | staff metadata | `ClanMetadataConsistencyTest` |
| 412 | `updateClanPlayer` | PLAYER | staff profile | `PlayerStateConsistencyTest` |

---

## RequestManager.java

| Line | Call | Aggregate | Target | Test |
|------|------|-----------|--------|------|
| 380 | `promote` | BOTH | remote promote apply | `ClanMembershipConsistencyTest` |
| 452,471 | `addPlayerToClan` | BOTH | invite accept | `ClanMembershipConsistencyTest` |
| 569,580 | promote/demote vote | BOTH | distributed leadership | `ClanMembershipConsistencyTest` |

---

## Listeners & tasks

| File | Line | Call | Aggregate | Target | Test |
|------|------|------|-----------|--------|------|
| SCPlayerListener / PlayerDeath | 51-52 | `updateClanPlayer` | PLAYER | KDR | `PlayerStateConsistencyTest` |
| CollectFeeTask | 82 | `removePlayerFromClan` | BOTH | upkeep kick | `ClanMetadataConsistencyTest` |
| ResignPrompt | 21 | `removePlayerFromClan` | BOTH | `removeMember` | `ClanMembershipConsistencyTest` |

---

## Conversations & bootstrap

| File | Line | Call | Aggregate | Target | Test |
|------|------|------|-----------|--------|------|
| CreateClanNamePrompt | 72 | `updateClan` | CLAN | rename | `ClanMetadataConsistencyTest` |
| CreateRankNamePrompt | 49 | `updateClan` | CLAN | rank CRUD | `ClanMetadataConsistencyTest` |
| SimpleClans | 546 | `updateClanPlayer` | PLAYER | join bootstrap | `PlayerStateConsistencyTest` |
| LanguageSelectorFrame | 53 | `updateClanPlayer` | PLAYER | locale | `PlayerStateConsistencyTest` |

---

## Legacy sync publish (no JDBC, must be removed Task 17)

| File | Lines | Call | Aggregate | Notes |
|------|-------|------|-----------|-------|
| ProxyManager / RedisManager / BungeeManager / NoOpProxyManager | various | `sendUpdate`/`sendDelete` | BOTH | Pub/Sub fan-out |
| RedisManager | 744 | `ObjectUtils.updateFields` on clan reload | CLAN | **Root desync bug** — see `LegacyClanReloadRegressionTest` |
| Update.java / UpdateClan.java | 48,35 | reload + merge | CLAN | Same bug path |

---

## Direct SQL outside StorageManager (non-state)

| File | Notes |
|------|-------|
| `StorageManager` kills table | `INSERT INTO sc_kills` — out of scope (not clan state) |
| League module | separate DB — out of scope |
| Economy ledger | separate storage — out of scope |

---

## Totals

| Category | Count |
|----------|------:|
| `updateClan` / clan metadata writes | 28 |
| `updateClanPlayer` profile writes | 14 |
| `updateClanPlayerMembership` / roster writes | 18 |
| `addPlayerToClan` / `removePlayerFromClan` / promote / demote / trust / rank (domain) | 22 |
| `sendUpdate` / `sendDelete` legacy sync | 12 |
| **Total mutation call sites inventoried** | **94** |

All entries have a assigned target mutation and coverage test; none marked "TBD".

---

## Regression characterized (Task 1)

`LegacyClanReloadRegressionTest` proves:

1. `retrieveOneClan` loads clan metadata **without roster**.
2. `ObjectUtils.updateFields(reloaded, current)` copies empty `members` list onto the live clan, wiping A+B.
3. Only a per-player reload (`replaceClanPlayer`) restores individual members — never the full roster atomically.

This is the defect the versioned repository + snapshot projection replaces.
