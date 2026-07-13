package net.sacredlabyrinth.phaed.simpleclans.proxy;

/**
 * Payload for cross-server clan invite requests.
 */
public final class InviteRequestPayload {

    private String targetName;
    private String clanTag;
    private String requesterName;
    private String message;

    public InviteRequestPayload() {
    }

    public InviteRequestPayload(String targetName, String clanTag, String requesterName, String message) {
        this.targetName = targetName;
        this.clanTag = clanTag;
        this.requesterName = requesterName;
        this.message = message;
    }

    public String getTargetName() {
        return targetName;
    }

    public String getClanTag() {
        return clanTag;
    }

    public String getRequesterName() {
        return requesterName;
    }

    public String getMessage() {
        return message;
    }
}
