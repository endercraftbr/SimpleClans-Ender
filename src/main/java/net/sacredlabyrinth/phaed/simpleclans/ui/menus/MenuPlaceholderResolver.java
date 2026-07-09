package net.sacredlabyrinth.phaed.simpleclans.ui.menus;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.managers.ClanManager;
import net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager;
import net.sacredlabyrinth.phaed.simpleclans.managers.SyncSettingsManager;
import net.sacredlabyrinth.phaed.simpleclans.utils.ChatUtils;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.SERVER_NAME;

public final class MenuPlaceholderResolver {

    private static final String PAPI_CLASS = "me.clip.placeholderapi.PlaceholderAPI";
    private final SettingsManager settingsManager;
    private final ClanManager clanManager;
    private final SyncSettingsManager syncSettingsManager;
    private @Nullable Method setPlaceholders;

    public MenuPlaceholderResolver() {
        SimpleClans plugin = SimpleClans.getInstance();
        this.settingsManager = plugin.getSettingsManager();
        this.clanManager = plugin.getClanManager();
        this.syncSettingsManager = plugin.getSyncSettingsManager();
        this.setPlaceholders = loadPlaceholderApiMethod();
    }

    MenuPlaceholderResolver(@Nullable SettingsManager settingsManager, @Nullable ClanManager clanManager,
                            @Nullable SyncSettingsManager syncSettingsManager) {
        this.settingsManager = settingsManager;
        this.clanManager = clanManager;
        this.syncSettingsManager = syncSettingsManager;
        this.setPlaceholders = loadPlaceholderApiMethod();
    }

    @Nullable
    private Method loadPlaceholderApiMethod() {
        try {
            Class<?> papi = Class.forName(PAPI_CLASS);
            return papi.getMethod("setPlaceholders", Player.class, String.class);
        } catch (ReflectiveOperationException ignored) {
            return null;
        }
    }

    @NotNull
    public String resolve(@NotNull String text, @NotNull Player player, @NotNull MenuContext context) {
        String resolved = replaceInternal(text, player, context);
        return applyPlaceholderApi(player, resolved);
    }

    @NotNull
    public List<String> resolveLore(@NotNull List<String> lore, @NotNull Player player, @NotNull MenuContext context) {
        List<String> resolved = new ArrayList<>(lore.size());
        for (String line : lore) {
            resolved.add(resolve(line, player, context));
        }
        return resolved;
    }

    @NotNull
    private String replaceInternal(@NotNull String text, @NotNull Player player, @NotNull MenuContext context) {
        String result = text;
        if (result.contains("{server_name}") && settingsManager != null) {
            result = result.replace("{server_name}", settingsManager.getColored(SERVER_NAME));
        }
        if (result.contains("{economy_group}") && syncSettingsManager != null) {
            result = result.replace("{economy_group}", syncSettingsManager.getEconomyGroupId());
        }
        result = result.replace("{player}", player.getName() != null ? player.getName() : "");
        result = result.replace("%player%", player.getName() != null ? player.getName() : "");

        Clan clan = context.getClan();
        if (clan == null && clanManager != null) {
            ClanPlayer cp = clanManager.getCreateClanPlayer(player.getUniqueId());
            clan = cp.getClan();
        }
        if (clan != null) {
            result = result.replace("{clan_tag}", clan.getColorTag());
            result = result.replace("{clan_name}", clan.getName());
            result = result.replace("{tag}", clan.getTag());
            result = result.replace("{name}", clan.getName());
            result = result.replace("{members}", String.valueOf(clan.getSize()));
            result = result.replace("{allies_count}", String.valueOf(clan.getAllies().size()));
            result = result.replace("{rivals_count}", String.valueOf(clan.getRivals().size()));
            result = applyContextClanPapiPlaceholders(result, clan);
        }

        for (Map.Entry<String, String> entry : context.placeholders().entrySet()) {
            String value = entry.getValue();
            if (value != null) {
                result = result.replace("{" + entry.getKey() + "}", value);
            }
        }
        return ChatUtils.parseColors(result);
    }

    @NotNull
    private String applyContextClanPapiPlaceholders(@NotNull String text, @NotNull Clan clan) {
        String result = text;
        result = result.replace("%simpleclans_clan_size%", String.valueOf(clan.getSize()));
        result = result.replace("%simpleclans_clan_allies_count%", String.valueOf(clan.getAllies().size()));
        result = result.replace("%simpleclans_clan_rivals_count%", String.valueOf(clan.getRivals().size()));
        return result;
    }

    @NotNull
    private String applyPlaceholderApi(@NotNull Player player, @NotNull String text) {
        if (setPlaceholders == null || Bukkit.getServer() == null) {
            return text;
        }
        Plugin papi = Bukkit.getPluginManager().getPlugin("PlaceholderAPI");
        if (papi == null || !papi.isEnabled()) {
            return text;
        }
        try {
            return (String) setPlaceholders.invoke(null, player, text);
        } catch (ReflectiveOperationException ex) {
            return text;
        }
    }
}
