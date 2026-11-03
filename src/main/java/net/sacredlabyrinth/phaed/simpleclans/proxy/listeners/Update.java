package net.sacredlabyrinth.phaed.simpleclans.proxy.listeners;

import net.sacredlabyrinth.phaed.simpleclans.proxy.RedisManager;
import net.sacredlabyrinth.phaed.simpleclans.utils.ObjectUtils;
import org.jetbrains.annotations.Nullable;

import java.util.logging.Level;

import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.debug;

public abstract class Update<T> extends MessageListener {

    public Update(RedisManager redis) {
        super(redis);
    }

    protected abstract Class<T> getType();

    protected abstract @Nullable T getCurrent(T t);

    protected abstract void insert(T t);

    /**
     * Captures identity that updateFields would overwrite. The live object is mutated in place,
     * so it cannot be read afterwards as the previous state.
     */
    protected @Nullable Object captureState(T current) {
        return null;
    }

    protected void afterUpdate(T current, @Nullable Object previousState) {
    }

    @Override
    public final void accept(String payload) {
        T t = getGson().fromJson(payload, getType());
        T current = getCurrent(t);
        if (current == null) {
            insert(t);
            afterUpdate(t, null);
            debug(String.format("Inserted %s", t));
            return;
        }
        Object previousState = captureState(current);
        try {
            ObjectUtils.updateFields(t, current);
        } catch (IllegalAccessException e) {
            redis.getPlugin().getLogger().log(Level.SEVERE, String.format("An error happened while updating %s", t), e);
            return;
        }
        afterUpdate(current, previousState);
        debug(String.format("Updated %s", t));
    }
}
