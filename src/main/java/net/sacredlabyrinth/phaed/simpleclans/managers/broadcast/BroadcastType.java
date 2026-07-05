package net.sacredlabyrinth.phaed.simpleclans.managers.broadcast;

import net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField;

public enum BroadcastType {
    CLAN_CREATED(ConfigField.BROADCAST_CLAN_CREATED),
    CLAN_DISBANDED(ConfigField.BROADCAST_CLAN_DISBANDED),
    MEMBER_JOINED(ConfigField.BROADCAST_MEMBER_JOINED),
    MEMBER_LEFT(ConfigField.BROADCAST_MEMBER_LEFT),
    RIVALRY_STARTED(ConfigField.BROADCAST_RIVALRY_STARTED),
    RIVALRY_ENDED(ConfigField.BROADCAST_RIVALRY_ENDED),
    ALLIANCE_FORMED(ConfigField.BROADCAST_ALLIANCE_FORMED),
    ALLIANCE_BROKEN(ConfigField.BROADCAST_ALLIANCE_BROKEN),
    WAR_STARTED(ConfigField.BROADCAST_WAR_STARTED),
    WAR_ENDED(ConfigField.BROADCAST_WAR_ENDED);

    private final ConfigField configField;

    BroadcastType(ConfigField configField) {
        this.configField = configField;
    }

    public ConfigField getConfigField() {
        return configField;
    }
}
