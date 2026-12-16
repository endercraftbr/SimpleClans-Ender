package net.sacredlabyrinth.phaed.simpleclans.managers;

import net.sacredlabyrinth.phaed.simpleclans.activeclan.RemoteClanSourceConfig;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueRole;
import net.sacredlabyrinth.phaed.simpleclans.proxy.SyncMethod;
import net.sacredlabyrinth.phaed.simpleclans.runtime.ClanRuntime;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

public class SyncSettingsManagerTest {

    @Test
    public void redisMethodMapsToRedis() throws IOException {
        SyncSettingsManager manager = manager("sync:\n  method: redis\n");

        assertEquals(SyncMethod.REDIS, manager.getMethod());
    }

    @Test
    public void unknownMethodMapsToNoneAndWarns() throws IOException {
        SyncSettingsManager manager = manager("sync:\n  method: strange\n");

        assertEquals(SyncMethod.NONE, manager.getMethod());
        assertFalse(manager.validate(true).isEmpty());
    }

    @Test
    public void redisWithEmptyUriWarns() throws IOException {
        SyncSettingsManager manager = manager("sync:\n  method: redis\n  redis:\n    uri: ''\n");

        assertFalse(manager.validate(true).isEmpty());
    }

    @Test
    public void multiInstanceWithoutMysqlWarnsWhenRequired() throws IOException {
        SyncSettingsManager manager = manager("sync:\n  method: bungeecord\n  require-mysql: true\n");

        assertFalse(manager.validate(false).isEmpty());
    }

    @Test
    public void emptyServerIdWarnsWhenMultiInstance() throws IOException {
        SyncSettingsManager manager = manager("sync:\n  method: bungeecord\ninstance:\n  server-id: ''\n");

        assertFalse(manager.validate(true).isEmpty());
    }

    @Test
    public void readsEconomyGroupId() throws IOException {
        SyncSettingsManager manager = manager("economy:\n  group-id: oneblock\ninstance:\n  server-id: survival\n");

        assertEquals("oneblock", manager.getEconomyGroupId());
    }

    @Test
    public void readsEconomyMaster() throws IOException {
        SyncSettingsManager manager = manager("economy:\n  master: true\n");

        assertTrue(manager.isEconomyMaster());
    }

    @Test
    public void emptyEconomyGroupIdFallsBackToServerId() throws IOException {
        SyncSettingsManager manager = manager("economy:\n  group-id: ''\ninstance:\n  server-id: survival\n");

        assertEquals("survival", manager.getEconomyGroupId());
    }

    @Test
    public void economyMasterWithoutMysqlWarnsWhenMultiInstance() throws IOException {
        SyncSettingsManager manager = manager("sync:\n  method: redis\n  redis:\n    uri: redis://localhost\n"
                + "economy:\n  master: true\n");

        assertFalse(manager.validate(false).isEmpty());
    }

    @Test
    public void redisWithoutDiscordChatWarns() throws IOException {
        SettingsManager settings = org.mockito.Mockito.mock(SettingsManager.class);
        org.mockito.Mockito.when(settings.is(SettingsManager.ConfigField.DISCORDCHAT_ENABLE)).thenReturn(false);

        SyncSettingsManager manager = manager("sync:\n  method: redis\n  redis:\n    uri: redis://localhost\n");
        List<String> warnings = manager.validate(settings);

        assertTrue(warnings.stream().anyMatch(w -> w.contains("discordchat.enable=false")));
    }

    @Test
    public void coreRoleWithoutGroupIdIsAllowed() throws IOException {
        SyncSettingsManager manager = manager("instance:\n  server-id: core-01\nleague:\n  role: core\n"
                + "  mysql:\n    host: localhost\n    database: league\n    username: user\n    table-prefix: sc_\n");

        assertEquals(LeagueRole.CORE, manager.getLeagueRole());
        assertEquals("", manager.getGroupId());
        assertTrue(manager.validateLeagueSettings().stream()
                .noneMatch(w -> w.contains("instance.group-id")));
    }

    @Test
    public void nodeWithoutGroupIdWarns() throws IOException {
        SyncSettingsManager manager = manager("instance:\n  server-id: node-01\nleague:\n  role: node\n"
                + "  mysql:\n    host: localhost\n    database: league\n    username: user\n    table-prefix: sc_\n");

        assertTrue(manager.validateLeagueSettings().stream()
                .anyMatch(w -> w.contains("instance.group-id")));
    }

    @Test
    public void invalidRoleWarns() throws IOException {
        SyncSettingsManager manager = manager("instance:\n  server-id: node-01\ninstance:\n  group-id: survival\n"
                + "league:\n  role: invalid\n  mysql:\n    host: localhost\n    database: league\n"
                + "    username: user\n    table-prefix: sc_\n");

        assertEquals(LeagueRole.NODE, manager.getLeagueRole());
        assertTrue(manager.validateLeagueSettings().stream()
                .anyMatch(w -> w.contains("league.role is invalid")));
    }

    @Test
    public void missingMysqlCredentialsWarn() throws IOException {
        SyncSettingsManager manager = manager("instance:\n  server-id: node-01\n  group-id: survival\n"
                + "league:\n  role: node\n");

        List<String> warnings = manager.validateLeagueSettings();
        assertTrue(warnings.stream().anyMatch(w -> w.contains("league.mysql.host")));
        assertTrue(warnings.stream().anyMatch(w -> w.contains("league.mysql.database")));
        assertTrue(warnings.stream().anyMatch(w -> w.contains("league.mysql.username")));
    }

    @Test
    public void groupIdIsTrimmedWithoutChangingCase() throws IOException {
        SyncSettingsManager manager = manager("instance:\n  group-id: '  Survival  '\n");

        assertEquals("Survival", manager.getGroupId());
    }

    @Test
    public void readsLeagueMysqlSettings() throws IOException {
        SyncSettingsManager manager = manager("league:\n  mysql:\n    host: db.example\n    port: 3307\n"
                + "    database: league_db\n    username: league_user\n    password: secret\n"
                + "    table-prefix: scx_\n");

        assertEquals("db.example", manager.getLeagueMysqlHost());
        assertEquals(3307, manager.getLeagueMysqlPort());
        assertEquals("league_db", manager.getLeagueMysqlDatabase());
        assertEquals("league_user", manager.getLeagueMysqlUsername());
        assertEquals("secret", manager.getLeagueMysqlPassword());
        assertEquals("scx_", manager.getLeagueTablePrefix());
    }

    @Test
    public void defaultRuntimeIsFull() throws IOException {
        SyncSettingsManager manager = manager("");

        assertEquals(ClanRuntime.FULL, manager.getRuntime());
    }

    @Test
    public void fullPlusNodeIsValidCombination() throws IOException {
        SyncSettingsManager manager = manager("instance:\n  runtime: full\nleague:\n  role: node\n");

        assertEquals(ClanRuntime.FULL, manager.getRuntime());
        assertTrue(manager.validate(true).stream().noneMatch(w -> w.contains("instance.runtime")));
        assertTrue(manager.getRuntime().supports(manager.getLeagueRole()));
    }

    @Test
    public void leagueOnlyPlusCoreIsValidCombination() throws IOException {
        SyncSettingsManager manager = manager("instance:\n  runtime: league-only\nleague:\n  role: core\n"
                + "  mysql:\n    host: localhost\n    database: league\n    username: user\n    table-prefix: sc_\n");

        assertEquals(ClanRuntime.LEAGUE_ONLY, manager.getRuntime());
        assertTrue(manager.validate(true).stream().noneMatch(w -> w.contains("instance.runtime")));
        assertTrue(manager.getRuntime().supports(manager.getLeagueRole()));
    }

    @Test
    public void eventsPlusCoreIsValidCombination() throws IOException {
        SyncSettingsManager manager = manager("instance:\n  runtime: events\nleague:\n  role: core\n"
                + "  mysql:\n    host: localhost\n    database: league\n    username: user\n    table-prefix: sc_\n"
                + "active-clan:\n  selection-worlds:\n    - world\n"
                + "clan-sources:\n  survival:\n    mysql:\n      host: localhost\n      database: sc_survival\n"
                + "      username: reader\n      table-prefix: sc_\n");

        assertEquals(ClanRuntime.EVENTS, manager.getRuntime());
        assertTrue(manager.validate(true).stream().noneMatch(w -> w.contains("instance.runtime")));
        assertTrue(manager.getRuntime().supports(manager.getLeagueRole()));
    }

    @Test
    public void fullPlusCoreIsRejected() throws IOException {
        SyncSettingsManager manager = manager("instance:\n  runtime: full\nleague:\n  role: core\n"
                + "  mysql:\n    host: localhost\n    database: league\n    username: user\n    table-prefix: sc_\n");

        assertTrue(manager.validate(true).stream().anyMatch(w -> w.contains("instance.runtime")
                && w.contains("league.role")));
        assertFalse(manager.getRuntime().supports(manager.getLeagueRole()),
                "combo must be detectable via ClanRuntime.supports so SimpleClans can hard-fail startup");
    }

    @Test
    public void leagueOnlyPlusNodeIsRejected() throws IOException {
        SyncSettingsManager manager = manager("instance:\n  runtime: league-only\nleague:\n  role: node\n"
                + "  mysql:\n    host: localhost\n    database: league\n    username: user\n    table-prefix: sc_\n");

        assertTrue(manager.validate(true).stream().anyMatch(w -> w.contains("instance.runtime")
                && w.contains("league.role")));
        assertFalse(manager.getRuntime().supports(manager.getLeagueRole()),
                "combo must be detectable via ClanRuntime.supports so SimpleClans can hard-fail startup");
    }

    @Test
    public void eventsPlusNodeIsRejected() throws IOException {
        SyncSettingsManager manager = manager("instance:\n  runtime: events\nleague:\n  role: node\n"
                + "  mysql:\n    host: localhost\n    database: league\n    username: user\n    table-prefix: sc_\n");

        assertTrue(manager.validate(true).stream().anyMatch(w -> w.contains("instance.runtime")
                && w.contains("league.role")));
        assertFalse(manager.getRuntime().supports(manager.getLeagueRole()),
                "combo must be detectable via ClanRuntime.supports so SimpleClans can hard-fail startup");
    }

    @Test
    public void unknownRuntimeValueThrows() throws IOException {
        SyncSettingsManager manager = manager("instance:\n  runtime: bogus\n");

        assertThrows(IllegalArgumentException.class, manager::getRuntime);
    }

    @Test
    public void unknownRuntimeValueWarnsWithoutThrowingDuringValidation() throws IOException {
        SyncSettingsManager manager = manager("instance:\n  runtime: bogus\n");

        assertTrue(manager.validate(true).stream().anyMatch(w -> w.contains("instance.runtime")));
    }

    @Test
    public void readsMainMysqlOnlyFromSyncYaml() throws IOException {
        SyncSettingsManager manager = manager("mysql:\n  enable: true\n  host: db.example\n  port: 3307\n"
                + "  database: sc_main\n  username: sc_user\n  password: secret\n  table_prefix: scx_\n");

        assertTrue(manager.isMainMysqlEnabled());
        assertEquals("db.example", manager.getMainMysqlHost());
        assertEquals(3307, manager.getMainMysqlPort());
        assertEquals("sc_main", manager.getMainMysqlDatabase());
        assertEquals("sc_user", manager.getMainMysqlUsername());
        assertEquals("secret", manager.getMainMysqlPassword());
        assertEquals("scx_", manager.getMainMysqlTablePrefix());
    }

    @Test
    public void mainMysqlDefaultsWhenAbsent() throws IOException {
        SyncSettingsManager manager = manager("");

        assertFalse(manager.isMainMysqlEnabled());
        assertEquals("localhost", manager.getMainMysqlHost());
        assertEquals(3306, manager.getMainMysqlPort());
        assertEquals("", manager.getMainMysqlDatabase());
        assertEquals("", manager.getMainMysqlUsername());
        assertEquals("", manager.getMainMysqlPassword());
        assertEquals("sc_", manager.getMainMysqlTablePrefix());
    }

    @Test
    public void requireMysqlWarnsOnlyWhenRuntimeIsFull() throws IOException {
        SyncSettingsManager manager = manager("instance:\n  runtime: full\nsync:\n  method: bungeecord\n"
                + "  require-mysql: true\n");

        assertTrue(manager.validate(false).stream().anyMatch(w -> w.contains("sync.require-mysql")));
    }

    @Test
    public void requireMysqlDoesNotApplyOutsideFullRuntime() throws IOException {
        SyncSettingsManager manager = manager("instance:\n  runtime: league-only\nsync:\n  method: bungeecord\n"
                + "  require-mysql: true\nleague:\n  role: core\n"
                + "  mysql:\n    host: localhost\n    database: league\n    username: user\n    table-prefix: sc_\n");

        assertTrue(manager.validate(false).stream().noneMatch(w -> w.contains("sync.require-mysql")));
    }

    @Test
    public void selectionWorldsAndClanSourcesNotValidatedOutsideEvents() throws IOException {
        SyncSettingsManager manager = manager("instance:\n  runtime: full\nleague:\n  role: node\n");

        assertTrue(manager.validate(true).stream().noneMatch(w -> w.contains("selection-worlds")
                || w.contains("clan-sources")));
    }

    @Test
    public void selectionWorldsRequiredInEventsRuntime() throws IOException {
        SyncSettingsManager manager = manager("instance:\n  runtime: events\nleague:\n  role: core\n"
                + "  mysql:\n    host: localhost\n    database: league\n    username: user\n    table-prefix: sc_\n"
                + "clan-sources:\n  survival:\n    mysql:\n      host: localhost\n      database: sc_survival\n"
                + "      username: reader\n      table-prefix: sc_\n");

        assertTrue(manager.validate(true).stream().anyMatch(w -> w.contains("active-clan.selection-worlds")));
    }

    @Test
    public void clanSourcesRequiredInEventsRuntime() throws IOException {
        SyncSettingsManager manager = manager("instance:\n  runtime: events\nleague:\n  role: core\n"
                + "  mysql:\n    host: localhost\n    database: league\n    username: user\n    table-prefix: sc_\n"
                + "active-clan:\n  selection-worlds:\n    - world\n");

        assertTrue(manager.validate(true).stream().anyMatch(w -> w.contains("clan-sources")));
    }

    @Test
    public void clanSourcesStructureValidatedInEventsRuntime() throws IOException {
        SyncSettingsManager manager = manager("instance:\n  runtime: events\nleague:\n  role: core\n"
                + "  mysql:\n    host: localhost\n    database: league\n    username: user\n    table-prefix: sc_\n"
                + "active-clan:\n  selection-worlds:\n    - world\n"
                + "clan-sources:\n  survival:\n    mysql:\n      host: ''\n      database: ''\n"
                + "      username: ''\n      table-prefix: '***'\n");

        List<String> warnings = manager.validate(true);
        assertTrue(warnings.stream().anyMatch(w -> w.contains("clan-sources.survival.mysql.host")));
        assertTrue(warnings.stream().anyMatch(w -> w.contains("clan-sources.survival.mysql.database")));
        assertTrue(warnings.stream().anyMatch(w -> w.contains("clan-sources.survival.mysql.username")));
        assertTrue(warnings.stream().anyMatch(w -> w.contains("clan-sources.survival.mysql.table-prefix")));
    }

    @Test
    public void activeClanSelectionWorldsAreReadInOrder() throws IOException {
        SyncSettingsManager manager = manager("active-clan:\n  selection-worlds:\n    - world\n    - lobby\n");

        assertEquals(new java.util.LinkedHashSet<>(java.util.Arrays.asList("world", "lobby")),
                manager.getActiveClanSelectionWorlds());
    }

    @Test
    public void getClanSourcesParsesConfiguredSources() throws IOException {
        SyncSettingsManager manager = manager("clan-sources:\n  survival:\n    mysql:\n      host: db1\n"
                + "      port: 3307\n      database: sc_survival\n      username: reader\n"
                + "      password: secret\n      table-prefix: sc_\n");

        Map<String, RemoteClanSourceConfig> sources = manager.getClanSources();

        assertEquals(1, sources.size());
        RemoteClanSourceConfig survival = sources.get("survival");
        assertEquals("db1", survival.getHost());
        assertEquals(3307, survival.getPort());
        assertEquals("sc_survival", survival.getDatabase());
        assertEquals("sc_players", survival.table("players"));
    }

    @Test
    public void getClanSourcesReturnsEmptyMapByDefault() throws IOException {
        SyncSettingsManager manager = manager("");

        assertTrue(manager.getClanSources().isEmpty());
    }

    private SyncSettingsManager manager(String yaml) throws IOException {
        File file = Files.createTempFile("simpleclans-sync", ".yml").toFile();
        Files.write(file.toPath(), yaml.getBytes("UTF-8"));
        return new SyncSettingsManager(file);
    }
}
