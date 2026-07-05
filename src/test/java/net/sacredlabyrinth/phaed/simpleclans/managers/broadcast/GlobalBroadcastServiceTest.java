package net.sacredlabyrinth.phaed.simpleclans.managers.broadcast;

import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.managers.ClanManager;
import net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class GlobalBroadcastServiceTest {

    private SimpleClans plugin;
    private SettingsManager settings;
    private ClanManager clanManager;
    private GlobalBroadcastService service;

    @BeforeEach
    void setUp() {
        plugin = mock(SimpleClans.class);
        settings = mock(SettingsManager.class);
        clanManager = mock(ClanManager.class);

        when(plugin.getSettingsManager()).thenReturn(settings);
        when(plugin.getClanManager()).thenReturn(clanManager);

        service = new GlobalBroadcastService(plugin);
    }

    @Test
    void skipsBroadcastWhenToggleDisabled() {
        when(settings.isBroadcastEnabled(BroadcastType.CLAN_CREATED)).thenReturn(false);

        service.broadcast(BroadcastType.CLAN_CREATED, "Clan Test was created!");

        verify(clanManager, never()).serverAnnounce(any());
    }

    @Test
    void announcesWhenToggleEnabled() {
        when(settings.isBroadcastEnabled(BroadcastType.CLAN_CREATED)).thenReturn(true);

        service.broadcast(BroadcastType.CLAN_CREATED, "Clan Test was created!");

        verify(clanManager).serverAnnounce("Clan Test was created!");
    }
}
