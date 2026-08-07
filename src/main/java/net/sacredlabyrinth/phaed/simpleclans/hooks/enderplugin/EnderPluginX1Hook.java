package net.sacredlabyrinth.phaed.simpleclans.hooks.enderplugin;

import org.bukkit.Bukkit;
import org.jetbrains.annotations.NotNull;

import java.lang.reflect.Method;
import java.util.UUID;

public final class EnderPluginX1Hook {

    private static final String PLUGIN_NAME = "EnderPlugin";
    private static final String API_CLASS = "br.com.endercraft.enderplugin.api.x1.X1Api";

    private static volatile boolean initialized;
    private static volatile boolean available;
    private static Method isDuelBetween;

    private EnderPluginX1Hook() {
    }

    public static boolean isDuelBetween(@NotNull UUID attacker, @NotNull UUID victim) {
        if (!ensureInitialized() || !available || isDuelBetween == null) {
            return false;
        }

        try {
            Object result = isDuelBetween.invoke(null, attacker, victim);
            return result instanceof Boolean && (Boolean) result;
        } catch (ReflectiveOperationException ignored) {
            return false;
        }
    }

    private static boolean ensureInitialized() {
        if (initialized) {
            return true;
        }

        synchronized (EnderPluginX1Hook.class) {
            if (initialized) {
                return true;
            }

            initialized = true;
            if (!Bukkit.getPluginManager().isPluginEnabled(PLUGIN_NAME)) {
                available = false;
                return true;
            }

            try {
                Class<?> apiClass = Class.forName(API_CLASS);
                isDuelBetween = apiClass.getMethod("isDuelBetween", UUID.class, UUID.class);
                available = true;
            } catch (ReflectiveOperationException ignored) {
                available = false;
            }
        }

        return true;
    }
}
