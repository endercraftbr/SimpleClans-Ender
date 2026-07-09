package net.sacredlabyrinth.phaed.simpleclans.proxy.listeners;

import com.google.common.io.ByteArrayDataOutput;
import com.google.common.io.ByteStreams;
import com.google.gson.Gson;
import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.managers.ClanManager;
import net.sacredlabyrinth.phaed.simpleclans.managers.StorageManager;
import net.sacredlabyrinth.phaed.simpleclans.proxy.BungeeManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BungeeSyncTest {

    private BungeeManager bungee;
    private SimpleClans plugin;
    private StorageManager storage;
    private ClanManager clanManager;

    @BeforeEach
    void setUp() {
        bungee = mock(BungeeManager.class);
        plugin = mock(SimpleClans.class);
        storage = mock(StorageManager.class);
        clanManager = mock(ClanManager.class);

        when(bungee.getPlugin()).thenReturn(plugin);
        when(bungee.getGson()).thenReturn(new Gson());
        when(plugin.getStorageManager()).thenReturn(storage);
        when(plugin.getClanManager()).thenReturn(clanManager);
    }

    @Test
    void updateClanTagPayloadReloadsClanFromStorage() {
        Clan reloaded = mock(Clan.class);
        when(reloaded.getTag()).thenReturn("TEST");
        when(storage.retrieveOneClan("TEST")).thenReturn(reloaded);

        new UpdateClan(bungee).accept(input("TEST"));

        verify(storage).retrieveOneClan("TEST");
        verify(clanManager).importClan(reloaded);
        verify(storage).applyClanBankStateToClan(reloaded);
    }

    @Test
    void updateClanLegacyJsonPayloadStillReloadsClanFromStorage() {
        Clan reloaded = mock(Clan.class);
        when(reloaded.getTag()).thenReturn("TEST");
        when(storage.retrieveOneClan("TEST")).thenReturn(reloaded);

        new UpdateClan(bungee).accept(input("{\"tag\":\"TEST\"}"));

        verify(storage).retrieveOneClan("TEST");
        verify(clanManager).importClan(reloaded);
    }

    private com.google.common.io.ByteArrayDataInput input(String payload) {
        ByteArrayDataOutput output = ByteStreams.newDataOutput();
        output.writeUTF(payload);
        return ByteStreams.newDataInput(output.toByteArray());
    }
}
