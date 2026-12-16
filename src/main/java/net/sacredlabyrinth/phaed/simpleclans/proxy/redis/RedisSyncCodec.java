package net.sacredlabyrinth.phaed.simpleclans.proxy.redis;

import com.google.gson.Gson;
import com.google.gson.JsonSyntaxException;
import org.jetbrains.annotations.Nullable;

public final class RedisSyncCodec {

    private final Gson gson;

    public RedisSyncCodec() {
        this(new Gson());
    }

    public RedisSyncCodec(Gson gson) {
        this.gson = gson;
    }

    public String encode(RedisSyncMessage message) {
        return gson.toJson(message);
    }

    public Gson getGson() {
        return gson;
    }

    public @Nullable RedisSyncMessage decode(String payload) {
        if (payload == null || payload.trim().isEmpty()) {
            return null;
        }
        try {
            RedisSyncMessage message = gson.fromJson(payload, RedisSyncMessage.class);
            if (message == null || !message.isSupportedVersion() || message.getType() == null) {
                return null;
            }
            return message;
        } catch (JsonSyntaxException ex) {
            return null;
        }
    }
}
