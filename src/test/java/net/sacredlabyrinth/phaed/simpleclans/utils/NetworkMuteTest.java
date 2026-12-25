package net.sacredlabyrinth.phaed.simpleclans.utils;

import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.model.user.User;
import net.luckperms.api.model.user.UserManager;
import net.luckperms.api.node.NodeType;
import net.luckperms.api.node.types.InheritanceNode;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.Collections;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class NetworkMuteTest {

    private boolean mutedWith(String group, boolean expired) {
        UUID uuid = UUID.randomUUID();
        InheritanceNode node = mock(InheritanceNode.class);
        when(node.getGroupName()).thenReturn(group);
        when(node.getValue()).thenReturn(true);
        when(node.hasExpired()).thenReturn(expired);
        User user = mock(User.class);
        doReturn(Collections.singletonList(node)).when(user).getNodes(NodeType.INHERITANCE);
        UserManager users = mock(UserManager.class);
        when(users.getUser(uuid)).thenReturn(user);
        LuckPerms luckPerms = mock(LuckPerms.class);
        when(luckPerms.getUserManager()).thenReturn(users);
        PluginManager plugins = mock(PluginManager.class);
        when(plugins.getPlugin("LuckPerms")).thenReturn(mock(Plugin.class));

        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class);
             MockedStatic<LuckPermsProvider> provider = mockStatic(LuckPermsProvider.class)) {
            bukkit.when(Bukkit::getPluginManager).thenReturn(plugins);
            provider.when(LuckPermsProvider::get).thenReturn(luckPerms);
            return NetworkMute.isMuted(uuid);
        }
    }

    @Test
    void onlyAnActiveMutedGroupCounts() {
        assertEquals(true, mutedWith("muted", false));
        assertEquals(false, mutedWith("muted", true));
        assertEquals(false, mutedWith("default", false));
    }
}
