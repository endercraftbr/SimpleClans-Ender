package net.sacredlabyrinth.phaed.simpleclans.utils;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.jetbrains.annotations.NotNull;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Applies player skins to skull items without the Minecraft 1.20.5+ gray "Dynamic" tooltip line.
 * Dynamic heads only store a UUID/name and resolve the skin at runtime; static heads include texture properties.
 */
public final class PlayerHeadUtils {

    private static final boolean PAPER_PROFILE_API;
    private static final Method CREATE_PROFILE;
    private static final Method COMPLETE_PROFILE;
    private static final Method SET_PLAYER_PROFILE;
    private static final Map<UUID, Object> PROFILE_CACHE = new ConcurrentHashMap<>();

    static {
        Method createProfile = null;
        Method completeProfile = null;
        Method setPlayerProfile = null;
        boolean available = false;
        try {
            createProfile = Bukkit.class.getMethod("createProfile", UUID.class, String.class);
            Class<?> profileClass = createProfile.getReturnType();
            completeProfile = profileClass.getMethod("complete", boolean.class);
            setPlayerProfile = SkullMeta.class.getMethod("setPlayerProfile", profileClass);
            available = true;
        } catch (ReflectiveOperationException ignored) {
            // Paper profile API unavailable (older Spigot builds).
        }
        CREATE_PROFILE = createProfile;
        COMPLETE_PROFILE = completeProfile;
        SET_PLAYER_PROFILE = setPlayerProfile;
        PAPER_PROFILE_API = available;
    }

    private PlayerHeadUtils() {
    }

    @SuppressWarnings("deprecation")
    public static void applyOwner(@NotNull ItemStack item, @NotNull OfflinePlayer player) {
        SkullMeta itemMeta = (SkullMeta) item.getItemMeta();
        if (itemMeta == null) {
            return;
        }
        if (PAPER_PROFILE_API && applyPaperProfile(itemMeta, player)) {
            item.setItemMeta(itemMeta);
            return;
        }
        try {
            itemMeta.setOwningPlayer(player);
        } catch (NoSuchMethodError ex) {
            String name = player.getName();
            if (name != null) {
                itemMeta.setOwner(name);
            }
        }
        item.setItemMeta(itemMeta);
    }

    public static void clearCache() {
        PROFILE_CACHE.clear();
    }

    private static boolean applyPaperProfile(@NotNull SkullMeta itemMeta, @NotNull OfflinePlayer player) {
        UUID uuid = player.getUniqueId();
        try {
            Object profile = PROFILE_CACHE.computeIfAbsent(uuid, ignored -> createCompletedProfile(player));
            if (profile == null) {
                return false;
            }
            SET_PLAYER_PROFILE.invoke(itemMeta, profile);
            return true;
        } catch (ReflectiveOperationException ex) {
            return false;
        }
    }

    private static Object createCompletedProfile(@NotNull OfflinePlayer player) {
        try {
            String name = player.getName() != null ? player.getName() : "";
            Object profile = CREATE_PROFILE.invoke(null, player.getUniqueId(), name);
            COMPLETE_PROFILE.invoke(profile, true);
            return profile;
        } catch (ReflectiveOperationException ex) {
            return null;
        }
    }
}
