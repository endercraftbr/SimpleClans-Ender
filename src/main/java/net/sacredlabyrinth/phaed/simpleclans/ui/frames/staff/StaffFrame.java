package net.sacredlabyrinth.phaed.simpleclans.ui.frames.staff;

import net.sacredlabyrinth.phaed.simpleclans.ui.menus.YamlMenuFrame;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import net.sacredlabyrinth.phaed.simpleclans.ui.SCFrame;

public class StaffFrame extends YamlMenuFrame {

    public StaffFrame(@Nullable SCFrame parent, @NotNull Player viewer) {
        super(parent, viewer, "staff");
    }
}
