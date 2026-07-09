package net.sacredlabyrinth.phaed.simpleclans.proxy.listeners;

import com.google.common.io.ByteArrayDataInput;
import net.sacredlabyrinth.phaed.simpleclans.proxy.BungeeManager;
import net.sacredlabyrinth.phaed.simpleclans.utils.ObjectUtils;
import org.jetbrains.annotations.Nullable;

import java.util.logging.Level;

import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.debug;

public abstract class Update<T> extends MessageListener {

    public Update(BungeeManager bungee) {
        super(bungee);
    }

    protected abstract Class<T> getType();

    protected abstract @Nullable T getCurrent(T t);

    protected abstract void insert(T t);

    protected @Nullable T read(ByteArrayDataInput data) {
        return getGson().fromJson(data.readUTF(), getType());
    }

    protected void afterInsert(T t) {
    }

    protected void afterUpdate(T current) {
    }

    @Override
    public final void accept(ByteArrayDataInput data) {
        T t = read(data);
        if (t == null) {
            return;
        }
        T current = getCurrent(t);
        if (current == null) {
            insert(t);
            afterInsert(t);
            debug(String.format("Inserted %s", t));
            return;
        }
        try {
            ObjectUtils.updateFields(t, current);
            afterUpdate(current);
        } catch (IllegalAccessException e) {
            bungee.getPlugin().getLogger().log(Level.SEVERE, String.format("An error happened while updating %s", t), e);
        }
        debug(String.format("Updated %s", t));
    }
}
