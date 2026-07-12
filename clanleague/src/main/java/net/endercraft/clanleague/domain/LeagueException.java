package net.endercraft.clanleague.domain;

public final class LeagueException extends Exception {

    private final String messageKey;

    public LeagueException(String messageKey) {
        super(messageKey);
        this.messageKey = messageKey;
    }

    public String getMessageKey() {
        return messageKey;
    }
}
