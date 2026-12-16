package net.sacredlabyrinth.phaed.simpleclans.activeclan;

import net.sacredlabyrinth.phaed.simpleclans.league.api.LeagueClanRef;
import net.sacredlabyrinth.phaed.simpleclans.league.api.LeagueGroupRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RemoteClanDirectoryTest {

    private final Map<String, Connection> openConnections = new HashMap<>();
    private final Map<String, String> jdbcUrls = new HashMap<>();
    private ExecutorService executor;

    @BeforeEach
    void setUp() throws Exception {
        openConnections.put("survival", createDatabase("survival"));
        openConnections.put("oneblock", createDatabase("oneblock"));
        executor = Executors.newFixedThreadPool(2);
    }

    @AfterEach
    void tearDown() throws Exception {
        executor.shutdownNow();
        for (Connection connection : openConnections.values()) {
            if (connection != null && !connection.isClosed()) {
                connection.close();
            }
        }
        openConnections.clear();
        jdbcUrls.clear();
    }

    @Test
    void returnsNoMembershipsWhenPlayerHasNoMembership() {
        RemoteClanDirectory directory = directory("survival", "oneblock");
        UUID uuid = UUID.randomUUID();

        List<LeagueClanRef> memberships = directory.findMemberships(uuid).toCompletableFuture().join();

        assertTrue(memberships.isEmpty());
        directory.close();
    }

    @Test
    void returnsSingleMembershipFromOneSource() throws Exception {
        UUID uuid = UUID.randomUUID();
        seedMembership("survival", uuid, 10L, "ALPHA", "Alpha Clan");

        RemoteClanDirectory directory = directory("survival", "oneblock");
        List<LeagueClanRef> memberships = directory.findMemberships(uuid).toCompletableFuture().join();

        assertEquals(1, memberships.size());
        assertEquals("survival", memberships.get(0).getGroupId());
        assertEquals(10L, memberships.get(0).getClanId());
        directory.close();
    }

    @Test
    void keepsSameTagInDifferentSourcesSeparate() throws Exception {
        UUID uuid = UUID.randomUUID();
        seedMembership("survival", uuid, 10L, "ALPHA", "Survival Alpha");
        seedMembership("oneblock", uuid, 20L, "ALPHA", "OneBlock Alpha");

        RemoteClanDirectory directory = directory("survival", "oneblock");
        List<LeagueClanRef> memberships = directory.findMemberships(uuid).toCompletableFuture().join();

        assertEquals(2, memberships.size());
        assertTrue(memberships.stream().anyMatch(ref -> "survival".equals(ref.getGroupId())));
        assertTrue(memberships.stream().anyMatch(ref -> "oneblock".equals(ref.getGroupId())));
        directory.close();
    }

    @Test
    void sortsCombinedResultsByGroupDisplayNameThenTagThenClanId() throws Exception {
        UUID uuid = UUID.randomUUID();
        seedMembership("oneblock", uuid, 1L, "ZETA", "OneBlock Zeta");
        seedMembership("survival", uuid, 2L, "ALPHA", "Survival Alpha");

        RemoteClanDirectory directory = directory("survival", "oneblock");
        List<LeagueClanRef> memberships = directory.findMemberships(uuid).toCompletableFuture().join();

        assertEquals(2, memberships.size());
        assertEquals("oneblock", memberships.get(0).getGroupId(), "OneBlock sorts before Survival");
        assertEquals("survival", memberships.get(1).getGroupId());
        directory.close();
    }

    @Test
    void findMembershipReturnsSelectedRefWhenStillMember() throws Exception {
        UUID uuid = UUID.randomUUID();
        seedMembership("survival", uuid, 10L, "ALPHA", "Alpha Clan");

        RemoteClanDirectory directory = directory("survival", "oneblock");
        LeagueClanRef selected = new LeagueClanRef("survival", 10L, "ALPHA", "Alpha Clan");

        Optional<LeagueClanRef> membership = directory.findMembership(uuid, selected).toCompletableFuture().join();

        assertTrue(membership.isPresent());
        assertEquals(10L, membership.get().getClanId());
        directory.close();
    }

    @Test
    void findMembershipReturnsEmptyWhenDifferentIdSameTag() throws Exception {
        UUID uuid = UUID.randomUUID();
        seedMembership("survival", uuid, 10L, "ALPHA", "Alpha Clan");

        RemoteClanDirectory directory = directory("survival", "oneblock");
        LeagueClanRef otherId = new LeagueClanRef("survival", 99L, "ALPHA", "Alpha Clan");

        Optional<LeagueClanRef> membership = directory.findMembership(uuid, otherId).toCompletableFuture().join();

        assertFalse(membership.isPresent());
        directory.close();
    }

    @Test
    void findMembershipQueriesOnlySelectedSource() throws Exception {
        UUID uuid = UUID.randomUUID();
        seedMembership("survival", uuid, 10L, "ALPHA", "Alpha Clan");
        breakSource("oneblock");

        RemoteClanDirectory directory = directory("survival", "oneblock");
        LeagueClanRef selected = new LeagueClanRef("survival", 10L, "ALPHA", "Alpha Clan");

        Optional<LeagueClanRef> membership = directory.findMembership(uuid, selected).toCompletableFuture().join();

        assertTrue(membership.isPresent(), "broken oneblock source must never be touched during revalidation");
        directory.close();
    }

    @Test
    void findMembershipFailsExceptionallyWhenSelectedSourceIsUnavailable() throws Exception {
        UUID uuid = UUID.randomUUID();
        breakSource("survival");

        RemoteClanDirectory directory = directory("survival", "oneblock");
        LeagueClanRef selected = new LeagueClanRef("survival", 10L, "ALPHA", "Alpha Clan");

        CompletionException ex = assertThrows(CompletionException.class,
                () -> directory.findMembership(uuid, selected).toCompletableFuture().join());
        assertTrue(ex.getCause() instanceof RemoteClanDirectoryException);
        directory.close();
    }

    @Test
    void failureOfOneSourceInvalidatesEntireDiscovery() throws Exception {
        UUID uuid = UUID.randomUUID();
        seedMembership("survival", uuid, 10L, "ALPHA", "Alpha Clan");
        breakSource("oneblock");

        RemoteClanDirectory directory = directory("survival", "oneblock");

        CompletionException ex = assertThrows(CompletionException.class,
                () -> directory.findMemberships(uuid).toCompletableFuture().join());
        assertTrue(ex.getCause() instanceof RemoteClanDirectoryException);
        directory.close();
    }

    @Test
    void constructorRejectsGroupWithoutCanonicalRegistryEntry() {
        Map<String, RemoteClanSourceConfig> sources = Map.of(
                "survival", sqliteConfig("survival"),
                "unregistered", sqliteConfig("oneblock"));

        assertThrows(IllegalArgumentException.class, () ->
                new RemoteClanDirectory(registry(), sources, executor));
    }

    @Test
    void closeIsIdempotent() {
        RemoteClanDirectory directory = directory("survival", "oneblock");

        directory.close();
        directory.close();
    }

    @Test
    void operationsAfterCloseFailExplicitly() {
        RemoteClanDirectory directory = directory("survival", "oneblock");
        directory.close();

        CompletionException ex = assertThrows(CompletionException.class,
                () -> directory.findMemberships(UUID.randomUUID()).toCompletableFuture().join());
        assertTrue(ex.getCause() instanceof RemoteClanDirectoryException);
    }

    private RemoteClanDirectory directory(String... groupIds) {
        Map<String, RemoteClanSourceConfig> sources = new HashMap<>();
        for (String groupId : groupIds) {
            sources.put(groupId, sqliteConfig(groupId));
        }
        return new RemoteClanDirectory(registry(), sources, executor);
    }

    private LeagueGroupRegistry registry() {
        return new LeagueGroupRegistry() {
            @Override
            public Optional<String> findDisplayName(String groupId) {
                if ("survival".equals(groupId)) {
                    return Optional.of("Survival");
                }
                if ("oneblock".equals(groupId)) {
                    return Optional.of("OneBlock");
                }
                return Optional.empty();
            }

            @Override
            public Map<String, String> getGroups() {
                return Map.of("survival", "Survival", "oneblock", "OneBlock");
            }
        };
    }

    private RemoteClanSourceConfig sqliteConfig(String groupId) {
        return new RemoteClanSourceConfig(groupId, "localhost", 0, jdbcUrls.get(groupId), "", "", "sc_");
    }

    private Connection createDatabase(String name) throws Exception {
        String url = "jdbc:sqlite:file:remoteclan-" + name + "-" + UUID.randomUUID() + "?mode=memory&cache=shared";
        Connection connection = DriverManager.getConnection(url);
        try (Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE sc_clans (id INTEGER PRIMARY KEY, tag TEXT NOT NULL, name TEXT NOT NULL);");
            statement.execute("CREATE TABLE sc_players (uuid TEXT NOT NULL, tag TEXT NOT NULL);");
        }
        jdbcUrls.put(name, url);
        return connection;
    }

    private void breakSource(String name) throws Exception {
        try (Statement statement = openConnections.get(name).createStatement()) {
            statement.execute("DROP TABLE sc_clans;");
        }
    }

    private void seedMembership(String source, UUID uuid, long clanId, String tag, String name) throws Exception {
        try (Connection connection = DriverManager.getConnection(jdbcUrls.get(source));
             Statement statement = connection.createStatement()) {
            statement.execute("INSERT INTO sc_clans (id, tag, name) VALUES (" + clanId + ", '" + tag + "', '" + name + "');");
            statement.execute("INSERT INTO sc_players (uuid, tag) VALUES ('" + uuid + "', '" + tag + "');");
        }
    }
}
