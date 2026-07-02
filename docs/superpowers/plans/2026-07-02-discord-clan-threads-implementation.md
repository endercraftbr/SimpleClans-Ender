# Discord Clan Threads Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace the active DiscordSRV clan integration with EnderVelocity-owned private Discord threads per clan, while preserving bidirectional clan chat.

**Architecture:** SimpleClans remains the source of truth and publishes clan/thread/chat events through its existing Redis sync path. EnderVelocity consumes those Redis events, resolves linked Discord users through `ec_discord_links`, creates/syncs/archives Discord private threads with JDA, and publishes Discord thread messages back to SimpleClans over Redis.

**Tech Stack:** Java 8 Bukkit/Paper plugin, Java 21 Velocity plugin, Redis/Jedis, Gson, JDA 5, MariaDB through EnderCore `SQLConnection`, JUnit 5, Mockito.

---

## Repository Roots

- SimpleClans: `C:\Users\tanz\Documents\develop\endercraft\2.forked\1.modified\SimpleClans`
- EnderVelocity: `C:\Users\tanz\Documents\develop\endercraft\1.own\EnderPlugin\endervelocity`
- EnderPlugin root for focused Maven commands: `C:\Users\tanz\Documents\develop\endercraft\1.own\EnderPlugin`

## File Structure

### SimpleClans

- Modify `src/main/java/net/sacredlabyrinth/phaed/simpleclans/proxy/redis/RedisSyncMessageType.java`: add clan-thread event types.
- Modify `src/main/java/net/sacredlabyrinth/phaed/simpleclans/proxy/redis/RedisSyncMessage.java`: add `previousClanTag` for tag rename events.
- Create `src/main/java/net/sacredlabyrinth/phaed/simpleclans/proxy/redis/ClanThreadChatPayload.java`: JSON payload for thread chat crossing Redis.
- Modify `src/main/java/net/sacredlabyrinth/phaed/simpleclans/proxy/ProxyManager.java`: expose clan-thread sync methods.
- Modify `src/main/java/net/sacredlabyrinth/phaed/simpleclans/proxy/RedisManager.java`: publish/consume new clan-thread events.
- Create `src/main/java/net/sacredlabyrinth/phaed/simpleclans/listeners/ClanThreadSyncListener.java`: publish lifecycle sync/archive events from Bukkit events.
- Modify `src/main/java/net/sacredlabyrinth/phaed/simpleclans/SimpleClans.java`: register the new listener.
- Modify `src/main/java/net/sacredlabyrinth/phaed/simpleclans/chat/handlers/DiscordChatHandler.java`: send Minecraft clan chat to Redis instead of DiscordSRV JDA.
- Modify `src/main/java/net/sacredlabyrinth/phaed/simpleclans/managers/ChatManager.java`: remove DiscordSRV bootstrapping and make the Discord chat handler depend on config, not plugin presence.
- Modify `src/main/java/net/sacredlabyrinth/phaed/simpleclans/commands/clan/LeaderCommands.java`: remove direct DiscordHook usage and turn `/clan discord create` into a sync request.
- Delete `src/main/java/net/sacredlabyrinth/phaed/simpleclans/hooks/discord/DiscordHook.java`.
- Delete `src/main/java/net/sacredlabyrinth/phaed/simpleclans/hooks/discord/exceptions/*.java`.
- Delete `src/test/java/net/sacredlabyrinth/phaed/simpleclans/hooks/DiscordHookTest.java`.
- Modify `src/main/resources/plugin.yml`: remove `DiscordSRV` softdepend and update the permission description.
- Modify `pom.xml`: remove the `com.discordsrv:discordsrv` dependency and `Scarsz-Nexus` repository.
- Modify `src/test/java/net/sacredlabyrinth/phaed/simpleclans/proxy/redis/RedisSyncCodecTest.java`: cover new event contract.

### EnderVelocity

- Create `src/main/java/br/com/endercraft/endervelocity/modules/clanthreads/ClanThreadChatPayload.java`: Redis chat payload matching SimpleClans.
- Create `src/main/java/br/com/endercraft/endervelocity/modules/clanthreads/ClanThreadRedisMessage.java`: Redis envelope compatible with SimpleClans.
- Create `src/main/java/br/com/endercraft/endervelocity/modules/clanthreads/ClanThreadRedisCodec.java`: Gson codec.
- Create `src/main/java/br/com/endercraft/endervelocity/modules/clanthreads/ClanThreadRecord.java`: thread mapping model.
- Create `src/main/java/br/com/endercraft/endervelocity/modules/clanthreads/ClanThreadMember.java`: resolved linked clan member model.
- Create `src/main/java/br/com/endercraft/endervelocity/modules/clanthreads/ClanThreadStorage.java`: mapping table and SimpleClans member queries.
- Create `src/main/java/br/com/endercraft/endervelocity/modules/clanthreads/ClanThreadDiscordService.java`: JDA thread create/sync/archive/send logic.
- Create `src/main/java/br/com/endercraft/endervelocity/modules/clanthreads/ClanThreadRedisBridge.java`: Redis subscriber/publisher.
- Create `src/main/java/br/com/endercraft/endervelocity/modules/clanthreads/ClanThreadDiscordListener.java`: JDA message listener for managed threads.
- Create `src/main/java/br/com/endercraft/endervelocity/modules/clanthreads/ClanThreadDiscordModule.java`: module wiring, startup reconciliation, shutdown.
- Modify `src/main/java/br/com/endercraft/endervelocity/EnderVelocity.java`: register/shutdown the module after database/JDA/Redis are available.
- Modify `src/main/resources/files/discord.yml`: add `clan-threads` config.
- Modify `src/main/java/br/com/endercraft/endervelocity/modules/discordlink/VincularCMD.java`, `DesvincularCMD.java`, `DiscordLinkSlashCommands.java`, `DiscordLinkAdminCMD.java`, and `DiscordLinkAdminSlashCommands.java`: call `reconcileByPlayerUuid` after each successful link or unlink.
- Add focused tests under `src/test/java/br/com/endercraft/endervelocity/modules/clanthreads/`.

---

### Task 1: SimpleClans Redis Contract

**Files:**
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/proxy/redis/RedisSyncMessageType.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/proxy/redis/RedisSyncMessage.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/proxy/redis/ClanThreadChatPayload.java`
- Modify: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/proxy/redis/RedisSyncCodecTest.java`

- [ ] **Step 1: Add failing Redis contract tests**

Append these tests to `RedisSyncCodecTest`:

```java
@Test
void serializesClanThreadSyncWithPreviousTag() {
    RedisSyncMessage message = new RedisSyncMessage(RedisSyncMessageType.CLAN_THREAD_SYNC, "survival-1")
            .setPreviousClanTag("old")
            .setClanTag("new");

    RedisSyncMessage decoded = codec.decode(codec.encode(message));

    assertNotNull(decoded);
    assertEquals(RedisSyncMessageType.CLAN_THREAD_SYNC, decoded.getType());
    assertEquals("old", decoded.getPreviousClanTag());
    assertEquals("new", decoded.getClanTag());
}

@Test
void serializesClanThreadChatPayload() {
    ClanThreadChatPayload payload = new ClanThreadChatPayload(
            ClanThreadChatPayload.Direction.MINECRAFT_TO_DISCORD,
            "abc",
            "00000000-0000-0000-0000-000000000001",
            "Tanz",
            "mensagem");
    RedisSyncMessage message = new RedisSyncMessage(RedisSyncMessageType.CLAN_THREAD_CHAT, "survival-1")
            .setClanTag("abc")
            .setPayload(codec.getGson().toJson(payload));

    RedisSyncMessage decoded = codec.decode(codec.encode(message));
    ClanThreadChatPayload decodedPayload = codec.getGson()
            .fromJson(decoded.getPayload(), ClanThreadChatPayload.class);

    assertNotNull(decoded);
    assertEquals(RedisSyncMessageType.CLAN_THREAD_CHAT, decoded.getType());
    assertEquals(ClanThreadChatPayload.Direction.MINECRAFT_TO_DISCORD, decodedPayload.getDirection());
    assertEquals("abc", decodedPayload.getClanTag());
    assertEquals("Tanz", decodedPayload.getPlayerName());
    assertEquals("mensagem", decodedPayload.getMessage());
}
```

- [ ] **Step 2: Run the failing test**

Run from SimpleClans root:

```powershell
.\mvnw.cmd -Dtest=RedisSyncCodecTest test
```

Expected: compile fails because `CLAN_THREAD_SYNC`, `CLAN_THREAD_CHAT`, `getPreviousClanTag`, `setPreviousClanTag`, `ClanThreadChatPayload`, and `getGson` do not exist.

- [ ] **Step 3: Add the message types**

Update `RedisSyncMessageType` to include:

```java
CLAN_THREAD_SYNC,
CLAN_THREAD_ARCHIVE,
CLAN_THREAD_CHAT,
```

Keep existing enum values unchanged.

- [ ] **Step 4: Add previous clan tag support**

Add this field and accessors to `RedisSyncMessage`:

```java
private String previousClanTag;

public @Nullable String getPreviousClanTag() {
    return previousClanTag;
}

public RedisSyncMessage setPreviousClanTag(String previousClanTag) {
    this.previousClanTag = previousClanTag;
    return this;
}
```

- [ ] **Step 5: Add the chat payload class**

Create `ClanThreadChatPayload.java`:

```java
package net.sacredlabyrinth.phaed.simpleclans.proxy.redis;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class ClanThreadChatPayload {

    private Direction direction;
    private String clanTag;
    private String playerUuid;
    private String playerName;
    private String message;

    public ClanThreadChatPayload() {
    }

    public ClanThreadChatPayload(@NotNull Direction direction, @NotNull String clanTag,
                                 @NotNull String playerUuid, @NotNull String playerName,
                                 @NotNull String message) {
        this.direction = direction;
        this.clanTag = clanTag;
        this.playerUuid = playerUuid;
        this.playerName = playerName;
        this.message = message;
    }

    public @Nullable Direction getDirection() {
        return direction;
    }

    public @Nullable String getClanTag() {
        return clanTag;
    }

    public @Nullable String getPlayerUuid() {
        return playerUuid;
    }

    public @Nullable String getPlayerName() {
        return playerName;
    }

    public @Nullable String getMessage() {
        return message;
    }

    public enum Direction {
        MINECRAFT_TO_DISCORD,
        DISCORD_TO_MINECRAFT
    }
}
```

- [ ] **Step 6: Expose Gson for tests and later consumers**

Add this method to `RedisSyncCodec`:

```java
public Gson getGson() {
    return gson;
}
```

- [ ] **Step 7: Run the contract tests**

Run:

```powershell
.\mvnw.cmd -Dtest=RedisSyncCodecTest test
```

Expected: `BUILD SUCCESS`.

- [ ] **Step 8: Commit SimpleClans Redis contract**

Run:

```powershell
git add src/main/java/net/sacredlabyrinth/phaed/simpleclans/proxy/redis/RedisSyncMessageType.java `
        src/main/java/net/sacredlabyrinth/phaed/simpleclans/proxy/redis/RedisSyncMessage.java `
        src/main/java/net/sacredlabyrinth/phaed/simpleclans/proxy/redis/RedisSyncCodec.java `
        src/main/java/net/sacredlabyrinth/phaed/simpleclans/proxy/redis/ClanThreadChatPayload.java `
        src/test/java/net/sacredlabyrinth/phaed/simpleclans/proxy/redis/RedisSyncCodecTest.java
git commit -m "feat: add clan thread redis contract"
```

---

### Task 2: SimpleClans Publishing And Inbound Chat

**Files:**
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/proxy/ProxyManager.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/proxy/RedisManager.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/listeners/ClanThreadSyncListener.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/SimpleClans.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/Clan.java`

- [ ] **Step 1: Add proxy methods with default no-op behavior**

Add these default methods to `ProxyManager`:

```java
default void sendClanThreadSync(String clanTag) {
}

default void sendClanThreadRename(String previousClanTag, String clanTag) {
}

default void sendClanThreadArchive(String clanTag) {
}

default void sendClanThreadChat(String clanTag, String playerUuid, String playerName, String message) {
}
```

- [ ] **Step 2: Implement Redis publishing**

Add these overrides to `RedisManager`:

```java
@Override
public void sendClanThreadSync(String clanTag) {
    publish(newMessage(RedisSyncMessageType.CLAN_THREAD_SYNC).setClanTag(clanTag));
}

@Override
public void sendClanThreadRename(String previousClanTag, String clanTag) {
    publish(newMessage(RedisSyncMessageType.CLAN_THREAD_SYNC)
            .setPreviousClanTag(previousClanTag)
            .setClanTag(clanTag));
}

@Override
public void sendClanThreadArchive(String clanTag) {
    publish(newMessage(RedisSyncMessageType.CLAN_THREAD_ARCHIVE).setClanTag(clanTag));
}

@Override
public void sendClanThreadChat(String clanTag, String playerUuid, String playerName, String message) {
    ClanThreadChatPayload payload = new ClanThreadChatPayload(
            ClanThreadChatPayload.Direction.MINECRAFT_TO_DISCORD,
            clanTag,
            playerUuid,
            playerName,
            message);
    publish(newMessage(RedisSyncMessageType.CLAN_THREAD_CHAT)
            .setClanTag(clanTag)
            .setPayload(gson.toJson(payload)));
}
```

Add imports for `ClanThreadChatPayload` and `RedisSyncMessageType` if the IDE does not insert them.

- [ ] **Step 3: Handle Discord-to-Minecraft chat in RedisManager**

Add this case to `handleMessageOnPrimaryThread`:

```java
case CLAN_THREAD_CHAT:
    handleClanThreadChat(message);
    break;
```

Add this method to `RedisManager`:

```java
private void handleClanThreadChat(RedisSyncMessage message) {
    ClanThreadChatPayload payload = gson.fromJson(message.getPayload(), ClanThreadChatPayload.class);
    if (payload == null
            || payload.getDirection() != ClanThreadChatPayload.Direction.DISCORD_TO_MINECRAFT
            || payload.getPlayerUuid() == null
            || payload.getClanTag() == null
            || payload.getMessage() == null) {
        return;
    }

    UUID uuid;
    try {
        uuid = UUID.fromString(payload.getPlayerUuid());
    } catch (IllegalArgumentException ignored) {
        return;
    }

    ClanPlayer clanPlayer = plugin.getClanManager().getClanPlayer(uuid);
    if (clanPlayer == null || clanPlayer.getClan() == null) {
        clanPlayer = plugin.getStorageManager().retrieveOneClanPlayer(uuid);
    }
    if (clanPlayer == null || clanPlayer.getClan() == null) {
        return;
    }
    if (!payload.getClanTag().equals(clanPlayer.getTag())) {
        return;
    }

    plugin.getChatManager().processChat(SCMessage.Source.DISCORD, ClanPlayer.Channel.CLAN,
            clanPlayer, payload.getMessage());
}
```

- [ ] **Step 4: Create the lifecycle listener**

Create `ClanThreadSyncListener.java`:

```java
package net.sacredlabyrinth.phaed.simpleclans.listeners;

import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.events.CreateClanEvent;
import net.sacredlabyrinth.phaed.simpleclans.events.DisbandClanEvent;
import net.sacredlabyrinth.phaed.simpleclans.events.PlayerJoinedClanEvent;
import net.sacredlabyrinth.phaed.simpleclans.events.PlayerKickedClanEvent;
import org.bukkit.event.EventHandler;

public final class ClanThreadSyncListener extends SCListener {

    public ClanThreadSyncListener(SimpleClans plugin) {
        super(plugin);
    }

    @EventHandler
    public void onClanCreate(CreateClanEvent event) {
        plugin.getProxyManager().sendClanThreadSync(event.getClan().getTag());
    }

    @EventHandler
    public void onClanDisband(DisbandClanEvent event) {
        plugin.getProxyManager().sendClanThreadArchive(event.getClan().getTag());
    }

    @EventHandler
    public void onPlayerJoinedClan(PlayerJoinedClanEvent event) {
        plugin.getProxyManager().sendClanThreadSync(event.getClan().getTag());
    }

    @EventHandler
    public void onPlayerKickedClan(PlayerKickedClanEvent event) {
        plugin.getProxyManager().sendClanThreadSync(event.getClan().getTag());
    }
}
```

- [ ] **Step 5: Register the lifecycle listener**

Add this line to `SimpleClans.registerEvents()`:

```java
pm.registerEvents(new ClanThreadSyncListener(this), this);
```

- [ ] **Step 6: Publish tag rename from the actual mutation point**

Modify `Clan.changeClanTag(String tag)` to capture the old tag and publish rename after storage update:

```java
public void changeClanTag(String tag) {
    String previousTag = getTag();
    setColorTag(tag);
    SimpleClans.getInstance().getStorageManager().updateClan(this);
    SimpleClans.getInstance().getProxyManager().sendClanThreadRename(previousTag, getTag());
}
```

- [ ] **Step 7: Run focused SimpleClans tests**

Run:

```powershell
.\mvnw.cmd -Dtest=RedisSyncCodecTest test
```

Expected: `BUILD SUCCESS`.

- [ ] **Step 8: Commit SimpleClans publishing**

Run:

```powershell
git add src/main/java/net/sacredlabyrinth/phaed/simpleclans/proxy/ProxyManager.java `
        src/main/java/net/sacredlabyrinth/phaed/simpleclans/proxy/RedisManager.java `
        src/main/java/net/sacredlabyrinth/phaed/simpleclans/listeners/ClanThreadSyncListener.java `
        src/main/java/net/sacredlabyrinth/phaed/simpleclans/SimpleClans.java `
        src/main/java/net/sacredlabyrinth/phaed/simpleclans/Clan.java
git commit -m "feat: publish clan thread sync events"
```

---

### Task 3: SimpleClans DiscordSRV Removal And Chat Bridge

**Files:**
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/chat/handlers/DiscordChatHandler.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/managers/ChatManager.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/commands/clan/LeaderCommands.java`
- Delete: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/hooks/discord/DiscordHook.java`
- Delete: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/hooks/discord/exceptions/CategoriesLimitException.java`
- Delete: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/hooks/discord/exceptions/ChannelExistsException.java`
- Delete: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/hooks/discord/exceptions/ChannelsLimitException.java`
- Delete: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/hooks/discord/exceptions/DiscordHookException.java`
- Delete: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/hooks/discord/exceptions/InvalidChannelException.java`
- Delete: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/hooks/DiscordHookTest.java`
- Modify: `src/main/resources/plugin.yml`
- Modify: `pom.xml`
- Modify: `src/main/resources/messages.properties`
- Modify: `src/main/resources/messages_pt_BR.properties`

- [ ] **Step 1: Rewrite DiscordChatHandler**

Replace `DiscordChatHandler` with this implementation:

```java
package net.sacredlabyrinth.phaed.simpleclans.chat.handlers;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.chat.ChatHandler;
import net.sacredlabyrinth.phaed.simpleclans.chat.SCMessage;
import net.sacredlabyrinth.phaed.simpleclans.utils.ChatUtils;
import org.jetbrains.annotations.NotNull;

import static net.sacredlabyrinth.phaed.simpleclans.ClanPlayer.Channel.CLAN;
import static net.sacredlabyrinth.phaed.simpleclans.chat.SCMessage.Source;
import static net.sacredlabyrinth.phaed.simpleclans.chat.SCMessage.Source.SPIGOT;
import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.DISCORDCHAT_ENABLE;
import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.DISCORDCHAT_FORMAT_TO;

public class DiscordChatHandler implements ChatHandler {

    @Override
    public void sendMessage(@NotNull SCMessage message) {
        if (message.getChannel() != CLAN) {
            return;
        }

        Clan clan = message.getSender().getClan();
        if (clan == null) {
            return;
        }

        String format = settingsManager.getString(DISCORDCHAT_FORMAT_TO);
        String formattedMessage = ChatUtils.stripColors(chatManager.parseChatFormat(format, message));
        plugin.getProxyManager().sendClanThreadChat(
                clan.getTag(),
                message.getSender().getUniqueId().toString(),
                message.getSender().getName(),
                formattedMessage);
    }

    @Override
    public boolean canHandle(Source source) {
        return source == SPIGOT && settingsManager.is(DISCORDCHAT_ENABLE);
    }
}
```

- [ ] **Step 2: Remove DiscordSRV bootstrapping from ChatManager**

Remove these imports from `ChatManager`:

```java
import github.scarsz.discordsrv.DiscordSRV;
import github.scarsz.discordsrv.api.Subscribe;
import github.scarsz.discordsrv.api.events.DiscordReadyEvent;
import github.scarsz.discordsrv.dependencies.jda.api.JDA;
import net.sacredlabyrinth.phaed.simpleclans.hooks.discord.DiscordHook;
```

Remove the `private DiscordHook discordHook;` field, the constructor block that subscribes to DiscordSRV, `registerDiscord`, `getDiscordHook`, and `isDiscordHookEnabled`.

- [ ] **Step 3: Replace the leader command Discord hook usage**

In `LeaderCommands`, remove these imports:

```java
import net.sacredlabyrinth.phaed.simpleclans.hooks.discord.DiscordHook;
import net.sacredlabyrinth.phaed.simpleclans.hooks.discord.exceptions.DiscordHookException;
import net.sacredlabyrinth.phaed.simpleclans.utils.CurrencyFormat;
```

Replace the `/clan discord create` method body with:

```java
public void discord(Player player, Clan clan) {
    plugin.getProxyManager().sendClanThreadSync(clan.getTag());
    ChatBlock.sendMessageKey(player, "discord.thread.sync.requested");
}
```

Remove unused static imports for `DISCORD_CREATION`, `ECONOMY_DISCORD_CREATION_PRICE`, and `ECONOMY_PURCHASE_DISCORD_CREATE`.

- [ ] **Step 4: Update user-facing messages**

In `messages.properties`, add:

```properties
discord.thread.sync.requested=&bDiscord clan thread synchronization requested.
```

In `messages_pt_BR.properties`, add:

```properties
discord.thread.sync.requested=&bSincronização da thread do clã no Discord solicitada.
```

- [ ] **Step 5: Remove DiscordSRV files and dependency**

Delete the Discord hook package and test listed in this task. In `plugin.yml`, remove this softdepend item:

```yaml
  - DiscordSRV
```

Change the permission description to:

```yaml
simpleclans.leader.discord.create:
  description: Can request Discord thread sync for his clan
```

In `pom.xml`, remove the `com.discordsrv:discordsrv` dependency and remove the `Scarsz-Nexus` repository if no other dependency uses it.

- [ ] **Step 6: Run compile**

Run:

```powershell
.\mvnw.cmd -DskipTests clean compile
```

Expected: `BUILD SUCCESS` and no `github.scarsz.discordsrv` imports remain.

- [ ] **Step 7: Confirm no DiscordSRV references remain in Java/plugin metadata**

Run:

```powershell
rg -n "DiscordSRV|github\.scarsz|discordsrv" src pom.xml
```

Expected: no output.

- [ ] **Step 8: Commit DiscordSRV removal**

Run:

```powershell
git add pom.xml src/main/resources/plugin.yml src/main/resources/messages.properties src/main/resources/messages_pt_BR.properties `
        src/main/java/net/sacredlabyrinth/phaed/simpleclans/chat/handlers/DiscordChatHandler.java `
        src/main/java/net/sacredlabyrinth/phaed/simpleclans/managers/ChatManager.java `
        src/main/java/net/sacredlabyrinth/phaed/simpleclans/commands/clan/LeaderCommands.java `
        src/main/java/net/sacredlabyrinth/phaed/simpleclans/hooks/discord `
        src/test/java/net/sacredlabyrinth/phaed/simpleclans/hooks/DiscordHookTest.java
git commit -m "feat: route discord clan chat through endervelocity"
```

---

### Task 4: EnderVelocity Redis Contract And Storage

**Files:**
- Create: `src/main/java/br/com/endercraft/endervelocity/modules/clanthreads/ClanThreadChatPayload.java`
- Create: `src/main/java/br/com/endercraft/endervelocity/modules/clanthreads/ClanThreadRedisMessage.java`
- Create: `src/main/java/br/com/endercraft/endervelocity/modules/clanthreads/ClanThreadRedisCodec.java`
- Create: `src/main/java/br/com/endercraft/endervelocity/modules/clanthreads/ClanThreadRecord.java`
- Create: `src/main/java/br/com/endercraft/endervelocity/modules/clanthreads/ClanThreadMember.java`
- Create: `src/main/java/br/com/endercraft/endervelocity/modules/clanthreads/ClanThreadStorage.java`
- Create: `src/test/java/br/com/endercraft/endervelocity/modules/clanthreads/ClanThreadRedisCodecTest.java`

- [ ] **Step 1: Add codec tests**

Create `ClanThreadRedisCodecTest.java` with tests for `CLAN_THREAD_SYNC` and `CLAN_THREAD_CHAT` round trips:

```java
package br.com.endercraft.endervelocity.modules.clanthreads;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ClanThreadRedisCodecTest {

    private final ClanThreadRedisCodec codec = new ClanThreadRedisCodec();

    @Test
    void decodesSimpleClansSyncEvent() {
        String payload = "{\"version\":\"v1\",\"type\":\"CLAN_THREAD_SYNC\",\"sourceServerId\":\"survival\",\"clanTag\":\"abc\"}";

        ClanThreadRedisMessage message = codec.decode(payload);

        assertNotNull(message);
        assertEquals("CLAN_THREAD_SYNC", message.getType());
        assertEquals("survival", message.getSourceServerId());
        assertEquals("abc", message.getClanTag());
    }

    @Test
    void encodesDiscordToMinecraftChat() {
        ClanThreadChatPayload chat = new ClanThreadChatPayload(
                ClanThreadChatPayload.Direction.DISCORD_TO_MINECRAFT,
                "abc",
                "00000000-0000-0000-0000-000000000001",
                "Tanz",
                "ola");
        ClanThreadRedisMessage message = ClanThreadRedisMessage.chat("endervelocity", "abc", codec.encodePayload(chat));

        ClanThreadRedisMessage decoded = codec.decode(codec.encode(message));
        ClanThreadChatPayload decodedChat = codec.decodePayload(decoded.getPayload());

        assertNotNull(decoded);
        assertEquals("CLAN_THREAD_CHAT", decoded.getType());
        assertEquals(ClanThreadChatPayload.Direction.DISCORD_TO_MINECRAFT, decodedChat.getDirection());
        assertEquals("ola", decodedChat.getMessage());
    }
}
```

- [ ] **Step 2: Create EnderVelocity payload and message classes**

Create Java classes matching the test. `ClanThreadRedisMessage` must use string `type` instead of a local enum so it tolerates future SimpleClans event values.

Use these factory methods:

```java
public static ClanThreadRedisMessage chat(String sourceServerId, String clanTag, String payload) {
    ClanThreadRedisMessage message = new ClanThreadRedisMessage("CLAN_THREAD_CHAT", sourceServerId);
    message.clanTag = clanTag;
    message.payload = payload;
    return message;
}
```

Also include getters for `version`, `type`, `sourceServerId`, `previousClanTag`, `clanTag`, `payload`, and `eventId`.

- [ ] **Step 3: Create the codec**

Create `ClanThreadRedisCodec` with:

```java
private final Gson gson = new Gson();

public String encode(ClanThreadRedisMessage message) {
    return gson.toJson(message);
}

public ClanThreadRedisMessage decode(String payload) {
    if (payload == null || payload.isBlank()) {
        return null;
    }
    ClanThreadRedisMessage message = gson.fromJson(payload, ClanThreadRedisMessage.class);
    if (message == null || !"v1".equals(message.getVersion())) {
        return null;
    }
    return message;
}

public String encodePayload(ClanThreadChatPayload payload) {
    return gson.toJson(payload);
}

public ClanThreadChatPayload decodePayload(String payload) {
    return gson.fromJson(payload, ClanThreadChatPayload.class);
}
```

- [ ] **Step 4: Create record/member models**

Create `ClanThreadRecord` with fields `clanTag`, `threadId`, `parentChannelId`, `archived`.

Create `ClanThreadMember` with fields `clanTag`, `minecraftUuid`, `minecraftName`, `discordId`.

Both classes need constructors and getters only.

- [ ] **Step 5: Create storage table and queries**

Create `ClanThreadStorage` with:

```java
public void createTable() {
    connection.execute("""
        CREATE TABLE IF NOT EXISTS ec_clan_threads (
            clan_tag VARCHAR(32) NOT NULL PRIMARY KEY,
            thread_id VARCHAR(32) NOT NULL,
            parent_channel_id VARCHAR(32) NOT NULL,
            archived BOOLEAN NOT NULL DEFAULT FALSE,
            created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
            updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
        ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
        """);
}
```

Add methods:

```java
public Optional<ClanThreadRecord> findThread(String clanTag)
public Optional<String> findClanTagByThreadId(String threadId)
public Optional<ClanThreadMember> findLinkedMemberByDiscordId(String clanTag, String discordId)
public void upsertThread(String clanTag, String threadId, String parentChannelId, boolean archived)
public void markArchived(String clanTag)
public List<String> listClanTags()
public List<ClanThreadMember> listLinkedMembers(String clanTag)
public Optional<String> findClanTagByPlayerUuid(String minecraftUuid)
```

Use these SimpleClans table queries:

```sql
SELECT p.tag, p.uuid, p.name, l.discord_id
FROM sc_players p
INNER JOIN sc_clans c ON c.tag = p.tag
INNER JOIN ec_discord_links l ON l.minecraft_uuid = p.uuid
WHERE p.tag = ? AND p.tag <> ''
```

```sql
SELECT DISTINCT tag
FROM sc_clans
ORDER BY tag ASC
```

```sql
SELECT tag
FROM sc_players
WHERE uuid = ? AND tag <> ''
LIMIT 1
```

- [ ] **Step 6: Run EnderVelocity tests**

Run from EnderPlugin root:

```powershell
mvn.cmd -pl endervelocity -Dtest=ClanThreadRedisCodecTest test
```

Expected: `BUILD SUCCESS`.

- [ ] **Step 7: Commit EnderVelocity contract and storage**

Run from EnderPlugin root:

```powershell
git add endervelocity/src/main/java/br/com/endercraft/endervelocity/modules/clanthreads `
        endervelocity/src/test/java/br/com/endercraft/endervelocity/modules/clanthreads
git commit -m "feat: add clan thread storage contract"
```

---

### Task 5: EnderVelocity Discord Thread Service

**Files:**
- Create: `src/main/java/br/com/endercraft/endervelocity/modules/clanthreads/ClanThreadDiscordService.java`
- Add tests if JDA can be mocked cleanly: `src/test/java/br/com/endercraft/endervelocity/modules/clanthreads/ClanThreadDiscordServiceTest.java`

- [ ] **Step 1: Implement service constructor and guards**

Create constructor:

```java
public ClanThreadDiscordService(JDA jda, ClanThreadStorage storage, DiscordApiQueue apiQueue,
                                String guildId, String parentChannelId) {
    this.jda = jda;
    this.storage = storage;
    this.apiQueue = apiQueue;
    this.guildId = guildId;
    this.parentChannelId = parentChannelId;
}
```

Add `isAvailable()`:

```java
public boolean isAvailable() {
    return jda != null
            && guildId != null && !guildId.isBlank()
            && parentChannelId != null && !parentChannelId.isBlank()
            && jda.getGuildById(guildId) != null;
}
```

- [ ] **Step 2: Implement clan reconciliation entrypoint**

Add:

```java
public void reconcileClan(String clanTag) {
    apiQueue.<Void>enqueue(() -> reconcileClanInternal(clanTag));
}
```

Internal behavior:

```java
private CompletableFuture<Void> reconcileClanInternal(String clanTag) {
    List<ClanThreadMember> members = storage.listLinkedMembers(clanTag);
    if (members.isEmpty()) {
        return CompletableFuture.completedFuture(null);
    }

    Guild guild = jda.getGuildById(guildId);
    if (guild == null) {
        logger.warning("[ClanThreads] Guild not found: " + guildId);
        return CompletableFuture.completedFuture(null);
    }

    TextChannel parent = guild.getTextChannelById(parentChannelId);
    if (parent == null) {
        logger.warning("[ClanThreads] Parent channel not found: " + parentChannelId);
        return CompletableFuture.completedFuture(null);
    }

    return ensureThread(parent, clanTag)
            .thenCompose(thread -> syncMembers(thread, members))
            .exceptionally(error -> {
                logger.warning("[ClanThreads] Failed to reconcile clan " + clanTag + ": " + error.getMessage());
                return null;
            });
}
```

- [ ] **Step 3: Implement thread creation/mapping**

Use thread name `clan-<tag>`:

```java
private CompletableFuture<ThreadChannel> ensureThread(TextChannel parent, String clanTag) {
    Optional<ClanThreadRecord> record = storage.findThread(clanTag);
    if (record.isPresent()) {
        ThreadChannel existing = parent.getGuild().getThreadChannelById(record.get().getThreadId());
        if (existing != null) {
            if (existing.isArchived()) {
                return existing.getManager().setArchived(false).submit().thenApply(ignored -> existing);
            }
            return CompletableFuture.completedFuture(existing);
        }
    }

    return parent.createThreadChannel("clan-" + clanTag, true)
            .submit()
            .thenApply(thread -> {
                storage.upsertThread(clanTag, thread.getId(), parentChannelId, false);
                logger.info("[ClanThreads] Created thread " + thread.getId() + " for clan " + clanTag);
                return thread;
            });
}
```

- [ ] **Step 4: Implement member sync**

Use JDA thread membership methods and remove stale members:

```java
private CompletableFuture<Void> syncMembers(ThreadChannel thread, List<ClanThreadMember> members) {
    Set<String> desiredDiscordIds = members.stream()
            .map(ClanThreadMember::getDiscordId)
            .collect(Collectors.toSet());

    return thread.retrieveThreadMembers().submit().thenCompose(currentMembers -> {
        Set<String> currentDiscordIds = currentMembers.stream()
                .map(member -> member.getUser().getId())
                .collect(Collectors.toSet());
        List<CompletableFuture<Void>> futures = new ArrayList<>();

        for (String discordId : desiredDiscordIds) {
            if (!currentDiscordIds.contains(discordId)) {
                futures.add(thread.addThreadMemberById(discordId).submit()
                        .exceptionally(error -> {
                            logger.warning("[ClanThreads] Could not add Discord user " + discordId
                                    + " to thread " + thread.getId() + ": " + error.getMessage());
                            return null;
                        }));
            }
        }

        for (String discordId : currentDiscordIds) {
            if (!desiredDiscordIds.contains(discordId)) {
                futures.add(thread.removeThreadMemberById(discordId).submit()
                        .exceptionally(error -> {
                            logger.warning("[ClanThreads] Could not remove Discord user " + discordId
                                    + " from thread " + thread.getId() + ": " + error.getMessage());
                            return null;
                        }));
            }
        }

        return CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]));
    });
}
```

- [ ] **Step 5: Implement archive**

Add:

```java
public void archiveClan(String clanTag) {
    apiQueue.<Void>enqueue(() -> archiveClanInternal(clanTag));
}

private CompletableFuture<Void> archiveClanInternal(String clanTag) {
    Optional<ClanThreadRecord> record = storage.findThread(clanTag);
    if (record.isEmpty()) {
        return CompletableFuture.completedFuture(null);
    }
    ThreadChannel thread = jda.getThreadChannelById(record.get().getThreadId());
    storage.markArchived(clanTag);
    if (thread == null) {
        return CompletableFuture.completedFuture(null);
    }
    return thread.getManager().setArchived(true).submit().thenApply(ignored -> null);
}
```

- [ ] **Step 6: Implement Minecraft-to-Discord send**

Add:

```java
public void sendClanMessage(String clanTag, String message) {
    apiQueue.<Void>enqueue(() -> sendClanMessageInternal(clanTag, message));
}

private CompletableFuture<Void> sendClanMessageInternal(String clanTag, String message) {
    return ensureThreadForExistingClan(clanTag)
            .thenCompose(thread -> thread.sendMessage(message).submit())
            .thenApply(ignored -> null)
            .exceptionally(error -> {
                logger.warning("[ClanThreads] Failed to send message for clan " + clanTag + ": " + error.getMessage());
                return null;
            });
}
```

Add this helper:

```java
private CompletableFuture<ThreadChannel> ensureThreadForExistingClan(String clanTag) {
    List<ClanThreadMember> members = storage.listLinkedMembers(clanTag);
    if (members.isEmpty()) {
        return CompletableFuture.failedFuture(new IllegalStateException("No linked members for clan " + clanTag));
    }
    Guild guild = jda.getGuildById(guildId);
    if (guild == null) {
        return CompletableFuture.failedFuture(new IllegalStateException("Guild not found: " + guildId));
    }
    TextChannel parent = guild.getTextChannelById(parentChannelId);
    if (parent == null) {
        return CompletableFuture.failedFuture(new IllegalStateException("Parent channel not found: " + parentChannelId));
    }
    return ensureThread(parent, clanTag);
}
```

- [ ] **Step 7: Commit thread service**

Run from EnderPlugin root:

```powershell
git add endervelocity/src/main/java/br/com/endercraft/endervelocity/modules/clanthreads/ClanThreadDiscordService.java `
        endervelocity/src/test/java/br/com/endercraft/endervelocity/modules/clanthreads/ClanThreadDiscordServiceTest.java
git commit -m "feat: manage discord clan threads"
```

---

### Task 6: EnderVelocity Redis Bridge And Discord Listener

**Files:**
- Create: `src/main/java/br/com/endercraft/endervelocity/modules/clanthreads/ClanThreadRedisBridge.java`
- Create: `src/main/java/br/com/endercraft/endervelocity/modules/clanthreads/ClanThreadDiscordListener.java`

- [ ] **Step 1: Implement Redis subscriber**

Create a bridge similar to `X1TransferBridge`, using `JedisPubSub`.

Core `onMessage` logic:

```java
ClanThreadRedisMessage message = codec.decode(payload);
if (message == null) {
    return;
}
switch (message.getType()) {
    case "CLAN_THREAD_SYNC":
        discordService.reconcileClan(message.getClanTag());
        break;
    case "CLAN_THREAD_ARCHIVE":
        discordService.archiveClan(message.getClanTag());
        break;
    case "CLAN_THREAD_CHAT":
        ClanThreadChatPayload chat = codec.decodePayload(message.getPayload());
        if (chat != null && chat.getDirection() == ClanThreadChatPayload.Direction.MINECRAFT_TO_DISCORD) {
            discordService.sendClanMessage(chat.getClanTag(), chat.getMessage());
        }
        break;
    default:
        break;
}
```

- [ ] **Step 2: Implement Redis publisher for Discord-to-Minecraft**

Add:

```java
public void publishDiscordMessage(String clanTag, String playerUuid, String playerName, String message) {
    ClanThreadChatPayload payload = new ClanThreadChatPayload(
            ClanThreadChatPayload.Direction.DISCORD_TO_MINECRAFT,
            clanTag,
            playerUuid,
            playerName,
            message);
    ClanThreadRedisMessage envelope = ClanThreadRedisMessage.chat("endervelocity", clanTag, codec.encodePayload(payload));
    try (Jedis jedis = jedisPool.getResource()) {
        jedis.publish(channel, codec.encode(envelope));
    }
}
```

- [ ] **Step 3: Implement Discord message listener**

Create `ClanThreadDiscordListener extends ListenerAdapter`.

In `onMessageReceived`:

```java
if (event.getAuthor().isBot()) {
    return;
}
if (!(event.getChannel() instanceof ThreadChannel thread)) {
    return;
}
Optional<String> clanTag = storage.findClanTagByThreadId(thread.getId());
if (clanTag.isEmpty()) {
    return;
}
Optional<ClanThreadMember> member = storage.findLinkedMemberByDiscordId(clanTag.get(), event.getAuthor().getId());
if (member.isEmpty()) {
    discordService.reconcileClan(clanTag.get());
    return;
}
String content = event.getMessage().getContentDisplay();
if (content == null || content.isBlank()) {
    return;
}
redisBridge.publishDiscordMessage(clanTag.get(), member.get().getMinecraftUuid(),
        member.get().getMinecraftName(), content);
```

Add `findClanTagByThreadId` and `findLinkedMemberByDiscordId` to `ClanThreadStorage` using `ec_clan_threads`, `sc_players`, and `ec_discord_links`.

- [ ] **Step 4: Commit Redis bridge and listener**

Run from EnderPlugin root:

```powershell
git add endervelocity/src/main/java/br/com/endercraft/endervelocity/modules/clanthreads/ClanThreadRedisBridge.java `
        endervelocity/src/main/java/br/com/endercraft/endervelocity/modules/clanthreads/ClanThreadDiscordListener.java `
        endervelocity/src/main/java/br/com/endercraft/endervelocity/modules/clanthreads/ClanThreadStorage.java
git commit -m "feat: bridge clan thread chat"
```

---

### Task 7: EnderVelocity Module Wiring And Config

**Files:**
- Create: `src/main/java/br/com/endercraft/endervelocity/modules/clanthreads/ClanThreadDiscordModule.java`
- Modify: `src/main/java/br/com/endercraft/endervelocity/EnderVelocity.java`
- Modify: `src/main/resources/files/discord.yml`

- [ ] **Step 1: Add config defaults**

Append to `discord.yml`:

```yaml
clan-threads:
  enabled: false
  guild-id: '873654816491044864'
  parent-channel-id: ''
  redis-channel: 'simpleclans:sync'
  reconcile-on-startup: true
```

- [ ] **Step 2: Create the module**

Create `ClanThreadDiscordModule` constructor:

```java
public ClanThreadDiscordModule(EnderVelocity plugin, DiscordLinkModule discordLinkModule) {
    this.plugin = plugin;
    this.storage = new ClanThreadStorage(Databases.sqlConnection);
    this.apiQueue = new DiscordApiQueue(
            Files.getDiscord().getBoolean("api-queue.enabled", true),
            Files.getDiscord().getInt("api-queue.max-operations-per-second", 3),
            Files.getDiscord().getInt("api-queue.queue-size-warning", 100));
    this.discordService = new ClanThreadDiscordService(
            JDAManager.jda,
            storage,
            apiQueue,
            Files.getDiscord().getString("clan-threads.guild-id"),
            Files.getDiscord().getString("clan-threads.parent-channel-id"));
    this.redisBridge = new ClanThreadRedisBridge(
            plugin,
            plugin.getJedisPool(),
            Files.getDiscord().getString("clan-threads.redis-channel", "simpleclans:sync"),
            discordService);
    this.discordListener = new ClanThreadDiscordListener(storage, discordService, redisBridge);
}
```

Add `enable()`:

```java
public boolean enable() {
    if (!Files.getDiscord().getBoolean("clan-threads.enabled", false)) {
        return false;
    }
    if (plugin.getJedisPool() == null) {
        logger.warning("[ClanThreads] Redis unavailable; module disabled.");
        return false;
    }
    if (!discordService.isAvailable()) {
        logger.warning("[ClanThreads] JDA, guild, or parent channel unavailable; module disabled.");
        return false;
    }
    JDAManager.jda.addEventListener(discordListener);
    redisBridge.start();
    if (Files.getDiscord().getBoolean("clan-threads.reconcile-on-startup", true)) {
        reconcileAll();
    }
    return true;
}
```

Add `shutdown()` that removes the JDA listener, shuts down Redis bridge, and shuts down the queue.

- [ ] **Step 3: Register module in EnderVelocity**

Add field:

```java
private ClanThreadDiscordModule clanThreadDiscordModule;
```

After `registerDiscordLinkModule();`, add:

```java
registerClanThreadDiscordModule();
```

Add method:

```java
public void registerClanThreadDiscordModule() {
    try {
        ClanThreadDiscordModule module = new ClanThreadDiscordModule(this, discordLinkModule);
        if (module.enable()) {
            clanThreadDiscordModule = module;
            logger.info("[ClanThreads] Discord clan threads module loaded.");
        } else {
            clanThreadDiscordModule = null;
            logger.info("[ClanThreads] Discord clan threads module disabled.");
        }
    } catch (Exception e) {
        clanThreadDiscordModule = null;
        logger.severe("[ClanThreads] Error loading module: " + e.getMessage());
        e.printStackTrace();
    }
}
```

In shutdown:

```java
if (clanThreadDiscordModule != null) clanThreadDiscordModule.shutdown();
```

- [ ] **Step 4: Commit wiring**

Run from EnderPlugin root:

```powershell
git add endervelocity/src/main/java/br/com/endercraft/endervelocity/modules/clanthreads/ClanThreadDiscordModule.java `
        endervelocity/src/main/java/br/com/endercraft/endervelocity/EnderVelocity.java `
        endervelocity/src/main/resources/files/discord.yml
git commit -m "feat: wire clan thread module"
```

---

### Task 8: Link/Unlink Reconciliation Hooks

**Files:**
- Modify: `src/main/java/br/com/endercraft/endervelocity/modules/discordlink/VincularCMD.java`
- Modify: `src/main/java/br/com/endercraft/endervelocity/modules/discordlink/DesvincularCMD.java`
- Modify: `src/main/java/br/com/endercraft/endervelocity/modules/discordlink/DiscordLinkSlashCommands.java`
- Modify: `src/main/java/br/com/endercraft/endervelocity/modules/discordlink/DiscordLinkAdminCMD.java`
- Modify: `src/main/java/br/com/endercraft/endervelocity/modules/discordlink/DiscordLinkAdminSlashCommands.java`
- Modify: `src/main/java/br/com/endercraft/endervelocity/modules/clanthreads/ClanThreadDiscordModule.java`

- [ ] **Step 1: Add public reconcile-by-player API**

Add this method to `ClanThreadDiscordModule`:

```java
public void reconcileByPlayerUuid(String minecraftUuid) {
    storage.findClanTagByPlayerUuid(minecraftUuid).ifPresent(discordService::reconcileClan);
}
```

- [ ] **Step 2: Add safe static accessor in EnderVelocity**

Add getter for `clanThreadDiscordModule` if Lombok `@Getter` is not enough for the call sites:

```java
public ClanThreadDiscordModule getClanThreadDiscordModule() {
    return clanThreadDiscordModule;
}
```

- [ ] **Step 3: Call reconcile after successful link/unlink**

After successful link creation or removal, add:

```java
if (EnderVelocity.plugin.getClanThreadDiscordModule() != null) {
    EnderVelocity.plugin.getClanThreadDiscordModule().reconcileByPlayerUuid(minecraftUuid);
}
```

Use the local UUID string variable already present in each command. If the local variable is named `uuidString`, pass `uuidString`; if it is named `minecraftUuid`, pass `minecraftUuid`.

- [ ] **Step 4: Compile**

Run from EnderPlugin root:

```powershell
mvn.cmd -pl endervelocity -DskipTests compile
```

Expected: `BUILD SUCCESS`.

- [ ] **Step 5: Commit link/unlink reconciliation**

Run from EnderPlugin root:

```powershell
git add endervelocity/src/main/java/br/com/endercraft/endervelocity/modules/discordlink `
        endervelocity/src/main/java/br/com/endercraft/endervelocity/modules/clanthreads/ClanThreadDiscordModule.java `
        endervelocity/src/main/java/br/com/endercraft/endervelocity/EnderVelocity.java
git commit -m "feat: reconcile clan threads on discord link changes"
```

---

### Task 9: Final Validation

**Files:**
- Verify both repositories.

- [ ] **Step 1: Run SimpleClans compile**

Run from SimpleClans root:

```powershell
.\mvnw.cmd -DskipTests clean compile
```

Expected: `BUILD SUCCESS`.

- [ ] **Step 2: Run SimpleClans focused tests**

Run:

```powershell
.\mvnw.cmd -Dtest=RedisSyncCodecTest test
```

Expected: `BUILD SUCCESS`.

- [ ] **Step 3: Run EnderVelocity focused tests**

Run from EnderPlugin root:

```powershell
mvn.cmd -pl endervelocity -Dtest=ClanThreadRedisCodecTest test
```

Expected: `BUILD SUCCESS`.

- [ ] **Step 4: Run EnderVelocity compile**

Run from EnderPlugin root:

```powershell
mvn.cmd -pl endervelocity -DskipTests compile
```

Expected: `BUILD SUCCESS`.

- [ ] **Step 5: Manual server validation**

Use a staging server with Redis, MySQL, EnderVelocity JDA, and `discord.yml` configured:

1. Enable Discord Developer Mode and copy the numeric channel id for the approved `clans` parent channel.
2. Set `discord.yml`:

```yaml
clan-threads:
  enabled: true
  guild-id: '873654816491044864'
  parent-channel-id: ''
  redis-channel: 'simpleclans:sync'
  reconcile-on-startup: true
```

Before starting the server, replace the empty `parent-channel-id` value with the copied numeric channel id.

3. Start EnderVelocity and SimpleClans.
4. Create a clan with one linked member.
5. Confirm a private thread named `clan-<tag>` appears under the configured channel.
6. Add another linked member to the clan.
7. Confirm the second member can view the thread.
8. Send clan chat in Minecraft.
9. Confirm the formatted message appears in the thread.
10. Send a message in the Discord thread from a linked clan member.
11. Confirm it appears in Minecraft clan chat.
12. Remove the member from the clan.
13. Confirm a reconciliation log appears and the member loses access to the thread.
14. Disband the clan.
15. Confirm the thread is archived.
16. Restart EnderVelocity.
17. Confirm reconciliation does not duplicate existing threads.

- [ ] **Step 6: Final status check**

Run in both repositories:

```powershell
git status --short
```

Expected: only intentional uncommitted files remain. If implementation commits were made task-by-task, both repos should be clean except user-owned unrelated work.
