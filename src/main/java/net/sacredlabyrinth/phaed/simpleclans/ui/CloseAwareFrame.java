package net.sacredlabyrinth.phaed.simpleclans.ui;

/**
 * Optional hook for frames that need to react when their inventory is closed.
 * Existing frames that do not implement this interface are unaffected.
 */
public interface CloseAwareFrame {

    void onClose();
}
