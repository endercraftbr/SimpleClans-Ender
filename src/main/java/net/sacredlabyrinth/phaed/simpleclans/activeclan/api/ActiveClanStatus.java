package net.sacredlabyrinth.phaed.simpleclans.activeclan.api;

/**
 * Public outcomes of an active-clan resolution. {@code MENU_OPENED} is intentionally absent —
 * the returned {@link java.util.concurrent.CompletionStage} stays pending while a menu is open.
 */
public enum ActiveClanStatus {
    READY,
    NO_CLAN,
    UNAVAILABLE,
    DENIED,
    CANCELLED
}
