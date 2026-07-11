package net.sacredlabyrinth.phaed.simpleclans.proxy;

/**
 * Envelope published to Redis Pub/Sub channels.
 */
public final class SyncEnvelope {

    private static final String VERSION = "v1";

    private String v;
    private String server;
    private String data;

    public SyncEnvelope() {
    }

    public SyncEnvelope(String server, String data) {
        this.v = VERSION;
        this.server = server;
        this.data = data;
    }

    public String getVersion() {
        return v;
    }

    public String getServer() {
        return server;
    }

    public String getData() {
        return data;
    }
}
