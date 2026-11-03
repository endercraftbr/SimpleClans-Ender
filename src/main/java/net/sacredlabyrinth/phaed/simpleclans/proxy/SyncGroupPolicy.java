package net.sacredlabyrinth.phaed.simpleclans.proxy;

/**
 * Decides whether a Redis sync envelope from another server belongs to this instance group.
 */
public final class SyncGroupPolicy {

    private SyncGroupPolicy() {
    }

    public static boolean accepts(String localGroupId, String originGroupId) {
        if (localGroupId == null || localGroupId.isEmpty()) {
            return false;
        }
        if (originGroupId == null || originGroupId.isEmpty()) {
            return false;
        }
        return localGroupId.equals(originGroupId);
    }
}
