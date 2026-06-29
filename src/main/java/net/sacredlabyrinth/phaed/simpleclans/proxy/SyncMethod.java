package net.sacredlabyrinth.phaed.simpleclans.proxy;

import java.util.Locale;

public enum SyncMethod {
    NONE,
    BUNGEECORD,
    REDIS;

    public static SyncMethod fromConfig(String value) {
        if (value == null) {
            return NONE;
        }
        try {
            return SyncMethod.valueOf(value.trim().toUpperCase(Locale.ROOT).replace('-', '_'));
        } catch (IllegalArgumentException ex) {
            return NONE;
        }
    }
}
