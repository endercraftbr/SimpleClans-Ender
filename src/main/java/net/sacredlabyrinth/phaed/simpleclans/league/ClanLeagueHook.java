package net.sacredlabyrinth.phaed.simpleclans.league;

import net.endercraft.clanleague.api.LeagueGroupRegistry;
import net.endercraft.clanleague.api.LeaguePointsService;
import net.endercraft.clanleague.api.LeagueQueryService;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager;
import org.bukkit.Bukkit;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.SYNC_INSTANCE_GROUP_ID;

public final class ClanLeagueHook {

    private final @Nullable SimpleClans plugin;
    private final @Nullable LeagueQueryService queries;
    private final @Nullable LeaguePointsService points;
    private final @Nullable LeagueGroupRegistry groups;
    private final String localGroupId;

    public ClanLeagueHook(@NotNull SimpleClans plugin) {
        this.plugin = plugin;
        this.queries = resolve(LeagueQueryService.class);
        this.points = resolve(LeaguePointsService.class);
        this.groups = resolve(LeagueGroupRegistry.class);
        this.localGroupId = readLocalGroupId(plugin.getSettingsManager());
    }

    public static ClanLeagueHook forTests(@Nullable LeagueQueryService queries,
                                          @Nullable LeaguePointsService points,
                                          @Nullable LeagueGroupRegistry groups,
                                          @Nullable String localGroupId) {
        return new ClanLeagueHook(null, queries, points, groups, localGroupId);
    }

    ClanLeagueHook(@Nullable SimpleClans plugin, @Nullable LeagueQueryService queries,
                   @Nullable LeaguePointsService points, @Nullable LeagueGroupRegistry groups,
                   @Nullable String localGroupId) {
        this.plugin = plugin;
        this.queries = queries;
        this.points = points;
        this.groups = groups;
        this.localGroupId = localGroupId == null ? "" : localGroupId.trim();
    }

    public boolean isAvailable() {
        return queries != null && points != null && groups != null && !localGroupId.isEmpty();
    }

    @Nullable
    public LeagueQueryService queries() {
        return queries;
    }

    @Nullable
    public LeaguePointsService points() {
        return points;
    }

    @Nullable
    public LeagueGroupRegistry groups() {
        return groups;
    }

    @NotNull
    public String localGroupId() {
        return localGroupId;
    }

    @NotNull
    public SimpleClans getPlugin() {
        if (plugin == null) {
            throw new IllegalStateException("ClanLeagueHook has no plugin reference");
        }
        return plugin;
    }

    @Nullable
    private static <T> T resolve(Class<T> service) {
        RegisteredServiceProvider<T> provider = Bukkit.getServicesManager().getRegistration(service);
        return provider == null ? null : provider.getProvider();
    }

    @NotNull
    private static String readLocalGroupId(@NotNull SettingsManager settings) {
        String groupId = settings.getString(SYNC_INSTANCE_GROUP_ID);
        return groupId == null ? "" : groupId.trim();
    }
}
