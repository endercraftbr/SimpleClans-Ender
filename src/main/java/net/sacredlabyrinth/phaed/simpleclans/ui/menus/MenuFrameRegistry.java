package net.sacredlabyrinth.phaed.simpleclans.ui.menus;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.Rank;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueException;
import net.sacredlabyrinth.phaed.simpleclans.league.LeaguePeriod;
import net.sacredlabyrinth.phaed.simpleclans.league.LeaguePeriodType;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueStanding;
import net.sacredlabyrinth.phaed.simpleclans.ui.InventoryDrawer;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCFrame;
import net.sacredlabyrinth.phaed.simpleclans.ui.frames.*;
import net.sacredlabyrinth.phaed.simpleclans.ui.frames.staff.ClanListFrame.Type;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

public final class MenuFrameRegistry {

    private final Map<String, Function<FrameOpenRequest, SCFrame>> factories = new HashMap<>();

    public MenuFrameRegistry() {
        registerDefaults();
    }

    public void open(@NotNull String frameId, @Nullable SCFrame parent, @NotNull Player viewer,
                     @NotNull MenuContext context) {
        String normalized = frameId.toLowerCase(Locale.ROOT);
        Function<FrameOpenRequest, SCFrame> factory = factories.get(normalized);
        if (factory == null) {
            SimpleClans.getInstance().getLogger().warning("Unknown menu frame: " + frameId);
            return;
        }
        SCFrame frame = factory.apply(new FrameOpenRequest(parent, viewer, context));
        if (frame != null) {
            InventoryDrawer.open(frame);
        }
    }

    private void registerDefaults() {
        SimpleClans plugin = SimpleClans.getInstance();
        if (plugin == null) {
            return;
        }

        register("roster", req -> {
            Clan clan = resolveClan(req);
            return clan == null ? null : new RosterFrame(req.viewer, req.parent, clan);
        });
        register("profile-roster", req -> {
            Clan clan = resolveClan(req);
            return clan == null ? null : new RosterFrame(req.viewer, req.parent, clan, "profile-roster", false, false);
        });
        register("clan-details", req -> {
            Clan clan = resolveClan(req);
            return clan == null ? null : ClanFrameFactory.createClanDetailsFrame(req.parent, req.viewer, clan);
        });
        register("clan-profile", req -> {
            Clan clan = resolveClan(req);
            return clan == null ? null : ClanFrameFactory.createClanProfileFrame(req.parent, req.viewer, clan);
        });
        register("staff-clan-details", req -> {
            Clan clan = req.context.getClan();
            return clan == null ? null : new net.sacredlabyrinth.phaed.simpleclans.ui.frames.staff.ClanDetailsFrame(
                    req.parent, req.viewer, clan);
        });
        register("player-details", req -> req.context.getTargetPlayer() == null ? null
                : new PlayerDetailsFrame(req.viewer, req.parent, req.context.getTargetPlayer()));
        register("staff-player-details", req -> req.context.getTargetPlayer() == null ? null
                : new net.sacredlabyrinth.phaed.simpleclans.ui.frames.staff.PlayerDetailsFrame(
                req.viewer, req.parent, req.context.getTargetPlayer()));
        register("clan-list", req -> new ClanListFrame(req.parent, req.viewer));
        register("leaderboard", req -> new LeaderboardFrame(req.viewer, req.parent));
        register("league-history", req -> new LeagueHistoryFrame(req.parent, req.viewer));
        register("bank-history", req -> {
            Clan clan = resolveClan(req);
            return clan == null ? null : new BankHistoryFrame(req.parent, req.viewer, clan);
        });
        register("league-ranking-monthly", req -> new LeagueRankingFrame(req.parent, req.viewer, LeaguePeriodType.MONTHLY));
        register("league-ranking-season", req -> new LeagueRankingFrame(req.parent, req.viewer, LeaguePeriodType.SEASON));
        register("league-ranking-history", req -> {
            LeaguePeriodType type = req.context.getLeaguePeriodType();
            String slug = req.context.getLeaguePeriodSlug();
            if (type == null) {
                return null;
            }
            return new LeagueRankingFrame(req.parent, req.viewer, type, slug);
        });
        register("league-clan-details", req -> {
            LeaguePeriodType type = req.context.getLeaguePeriodType();
            String slug = req.context.getLeaguePeriodSlug();
            String clanTag = req.context.getLeagueClanTag();
            if (type == null || clanTag == null) {
                return null;
            }
            try {
                LeaguePeriod period = plugin.getLeagueManager().resolvePeriod(type, slug);
                LeagueStanding standing = plugin.getLeagueManager().getStandings(period).stream()
                        .filter(s -> s.getClanTag().equalsIgnoreCase(clanTag))
                        .findFirst()
                        .orElse(null);
                return standing == null ? null
                        : new LeagueClanDetailsFrame(req.parent, req.viewer, period, standing);
            } catch (LeagueException ex) {
                return null;
            }
        });
        register("language-selector", req -> new LanguageSelectorFrame(req.parent, req.viewer));
        register("pending-invites", req -> new PendingInvitesFrame(req.parent, req.viewer));
        register("staff", req -> new net.sacredlabyrinth.phaed.simpleclans.ui.frames.staff.StaffFrame(req.parent, req.viewer));
        register("invite", req -> {
            Clan clan = resolveClan(req);
            return clan == null || !ClanFrameFactory.isClanMember(clan, req.viewer)
                    ? null : new InviteFrame(req.parent, req.viewer);
        });
        register("coords", req -> {
            Clan clan = resolveClan(req);
            return clan == null || !ClanFrameFactory.isClanMember(clan, req.viewer)
                    ? null : new CoordsFrame(req.viewer, req.parent, clan);
        });
        register("allies", req -> {
            Clan clan = resolveClan(req);
            return clan == null ? null : new AlliesFrame(req.viewer, req.parent, clan);
        });
        register("profile-allies", req -> {
            Clan clan = resolveClan(req);
            return clan == null ? null : new AlliesFrame(req.viewer, req.parent, clan, "profile-allies", false);
        });
        register("rivals", req -> {
            Clan clan = resolveClan(req);
            return clan == null ? null : new RivalsFrame(req.viewer, req.parent, clan);
        });
        register("profile-rivals", req -> {
            Clan clan = resolveClan(req);
            return clan == null ? null : new RivalsFrame(req.viewer, req.parent, clan, "profile-rivals", false);
        });
        register("add-ally", req -> {
            Clan clan = resolveClan(req);
            return clan == null || !ClanFrameFactory.isClanMember(clan, req.viewer)
                    ? null : new AddAllyFrame(req.parent, req.viewer, clan);
        });
        register("add-rival", req -> {
            Clan clan = resolveClan(req);
            return clan == null || !ClanFrameFactory.isClanMember(clan, req.viewer)
                    ? null : new AddRivalFrame(req.parent, req.viewer, clan);
        });
        register("ranks", req -> {
            Clan clan = resolveClan(req);
            return clan == null || !ClanFrameFactory.isClanMember(clan, req.viewer)
                    ? null : new RanksFrame(req.parent, req.viewer, clan, req.context.getTargetPlayer());
        });
        register("add-permission", req -> {
            Clan clan = resolveClan(req);
            String rankName = req.context.placeholders().get("rank_name");
            Rank rank = clan == null || rankName == null ? null : clan.getRank(rankName);
            return rank == null ? null : new AddPermissionFrame(req.parent, req.viewer, rank);
        });
        register("staff-clan-list-all", req -> new net.sacredlabyrinth.phaed.simpleclans.ui.frames.staff.ClanListFrame(
                req.parent, req.viewer, Type.ALL, null));
        register("staff-clan-list-unverified", req -> new net.sacredlabyrinth.phaed.simpleclans.ui.frames.staff.ClanListFrame(
                req.parent, req.viewer, Type.UNVERIFIED, null));
        register("staff-player-list-all", req -> new net.sacredlabyrinth.phaed.simpleclans.ui.frames.staff.PlayerListFrame(
                req.viewer, req.parent, false));
        register("staff-clan-list-place", req -> new net.sacredlabyrinth.phaed.simpleclans.ui.frames.staff.ClanListFrame(
                req.parent, req.viewer, Type.PLACE, req.context.getTargetPlayer()));
        register("staff-player-list-online", req -> new net.sacredlabyrinth.phaed.simpleclans.ui.frames.staff.PlayerListFrame(
                req.viewer, req.parent, true));
    }

    public void register(@NotNull String id, @NotNull Function<FrameOpenRequest, SCFrame> factory) {
        factories.put(id.toLowerCase(Locale.ROOT), factory);
    }

    @Nullable
    private Clan resolveClan(@NotNull FrameOpenRequest req) {
        if (req.context.getClan() != null) {
            return req.context.getClan();
        }
        ClanPlayer cp = SimpleClans.getInstance().getClanManager().getCreateClanPlayer(req.viewer.getUniqueId());
        return cp.getClan();
    }

    public static final class FrameOpenRequest {
        private final @Nullable SCFrame parent;
        private final @NotNull Player viewer;
        private final @NotNull MenuContext context;

        public FrameOpenRequest(@Nullable SCFrame parent, @NotNull Player viewer, @NotNull MenuContext context) {
            this.parent = parent;
            this.viewer = viewer;
            this.context = context;
        }
    }
}
