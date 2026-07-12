package net.endercraft.clanleague.util;

import net.endercraft.clanleague.ClanLeaguePlugin;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.PropertyResourceBundle;
import java.util.ResourceBundle;

public final class LeagueMessages {

    private static ResourceBundle bundle;

    private LeagueMessages() {
    }

    public static String get(ClanLeaguePlugin plugin, String key) {
        return format(plugin, key);
    }

    public static String format(ClanLeaguePlugin plugin, String key, Object... args) {
        String template = lookup(key);
        if (args.length == 0) {
            return template;
        }
        return String.format(template, args);
    }

    private static String lookup(String key) {
        ResourceBundle loaded = bundle();
        if (loaded.containsKey(key)) {
            return loaded.getString(key);
        }
        return key;
    }

    private static synchronized ResourceBundle bundle() {
        if (bundle == null) {
            try (InputStream stream = ClanLeaguePlugin.class.getClassLoader().getResourceAsStream("messages.properties")) {
                if (stream == null) {
                    bundle = emptyBundle();
                } else {
                    bundle = new PropertyResourceBundle(new InputStreamReader(stream, StandardCharsets.UTF_8));
                }
            } catch (IOException ex) {
                bundle = emptyBundle();
            }
        }
        return bundle;
    }

    private static ResourceBundle emptyBundle() {
        try {
            return new PropertyResourceBundle(new java.io.StringReader(""));
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
