package net.sacredlabyrinth.phaed.simpleclans.proxy;

/**
 * Envelope published to Redis Pub/Sub channels.
 */
public final class SyncEnvelope {

    private static final String VERSION = "v1";

    private String v;
    private String server;
    private String groupId;
    private String data;

    public SyncEnvelope() {
    }

    public SyncEnvelope(String server, String data) {
        this(server, "", data);
    }

    public SyncEnvelope(String server, String groupId, String data) {
        this.v = VERSION;
        this.server = server;
        this.groupId = groupId;
        this.data = data;
    }

    public String getVersion() {
        return v;
    }

    public String getServer() {
        return server;
    }

    public String getGroupId() {
        return groupId;
    }

    public String getData() {
        return data;
    }
}
