package net.sacredlabyrinth.phaed.simpleclans.ui.frames;

import net.sacredlabyrinth.phaed.simpleclans.ui.menus.MenuContext;
import net.sacredlabyrinth.phaed.simpleclans.ui.menus.YamlMenuFrame;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public class MainFrame extends YamlMenuFrame {

    public MainFrame(@NotNull Player viewer) {
        super(null, viewer, "main");
    }

    public MainFrame(@NotNull Player viewer, @NotNull MenuContext context) {
        super(null, viewer, "main", context);
    }
}
