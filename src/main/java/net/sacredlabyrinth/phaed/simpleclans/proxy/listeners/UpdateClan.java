package net.sacredlabyrinth.phaed.simpleclans.proxy.listeners;

import com.google.common.io.ByteArrayDataInput;
import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.proxy.BungeeManager;
import org.jetbrains.annotations.Nullable;

public class UpdateClan extends Update<Clan> {

    public UpdateClan(BungeeManager bungee) {
        super(bungee);
    }

    @Override
    public boolean isBungeeSubchannel() {
        return false;
    }

    @Override
    protected Class<Clan> getType() {
        return Clan.class;
    }

    @Override
    protected @Nullable Clan read(ByteArrayDataInput data) {
        String payload = data.readUTF();
        String tag = payload;
        if (payload.trim().startsWith("{")) {
            Clan legacy = getGson().fromJson(payload, Clan.class);
            if (legacy == null) {
                return null;
            }
            tag = legacy.getTag();
        }
        Clan reloaded = bungee.getPlugin().getStorageManager().retrieveOneClan(tag);
        if (reloaded == null) {
            getClanManager().removeClan(tag);
        }
        return reloaded;
    }

    @Override
    protected @Nullable Clan getCurrent(Clan clan) {
        return getClanManager().getClan(clan.getTag());
    }

    @Override
    protected void insert(Clan clan) {
        getClanManager().importClan(clan);
    }

    @Override
    protected void afterInsert(Clan clan) {
        bungee.getPlugin().getStorageManager().applyClanBankStateToClan(clan);
    }

    @Override
    protected void afterUpdate(Clan clan) {
        bungee.getPlugin().getStorageManager().applyClanBankStateToClan(clan);
    }

}
