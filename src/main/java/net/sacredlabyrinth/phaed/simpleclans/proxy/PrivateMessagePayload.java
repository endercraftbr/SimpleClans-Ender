package net.sacredlabyrinth.phaed.simpleclans.proxy;

/**
 * Payload for cross-server private messages.
 */
public final class PrivateMessagePayload {

    private String target;
    private String message;

    public PrivateMessagePayload() {
    }

    public PrivateMessagePayload(String target, String message) {
        this.target = target;
        this.message = message;
    }

    public String getTarget() {
        return target;
    }

    public String getMessage() {
        return message;
    }
}
