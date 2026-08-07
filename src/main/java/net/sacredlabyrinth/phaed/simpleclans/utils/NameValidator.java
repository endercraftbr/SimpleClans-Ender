package net.sacredlabyrinth.phaed.simpleclans.utils;

import net.sacredlabyrinth.phaed.simpleclans.managers.PermissionsManager;
import net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.lang;
import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.CLAN_MAX_LENGTH;
import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.CLAN_MIN_LENGTH;

public class NameValidator {
    private final SettingsManager settings;
    private final PermissionsManager permissions;

    public NameValidator(@NotNull SettingsManager settings, @NotNull PermissionsManager permissions) {
        this.settings = settings;
        this.permissions = permissions;
    }

    /**
     * Validates a clan name.
     *
     * @param sender player or staff who set the name
     * @param name   clan name
     * @return error message if any
     */
    public Optional<String> validate(@Nullable CommandSender sender, @NotNull String name) {
        if (!hasBypass(sender) && ChatUtils.containsFormatting(name)) {
            return Optional.of(lang("your.clan.name.cannot.contain.color.codes", sender));
        }

        if (!hasBypass(sender)) {
            String cleanName = ChatUtils.stripColors(name);
            int maxLength = settings.getInt(CLAN_MAX_LENGTH);
            if (cleanName.length() > maxLength) {
                return Optional.of(lang("your.clan.name.cannot.be.longer.than.characters", sender, maxLength));
            }
            int minLength = settings.getInt(CLAN_MIN_LENGTH);
            if (cleanName.length() <= minLength) {
                return Optional.of(lang("your.clan.name.must.be.longer.than.characters", sender, minLength));
            }
        }

        return Optional.empty();
    }

    private boolean hasBypass(@Nullable CommandSender sender) {
        return sender instanceof Player && permissions.has((Player) sender, "simpleclans.mod.bypass");
    }
}
