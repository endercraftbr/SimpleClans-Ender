package net.sacredlabyrinth.phaed.simpleclans.ui.frames;

import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.language.LanguageResource;
import net.sacredlabyrinth.phaed.simpleclans.managers.ClanStateMutationBridge;
import net.sacredlabyrinth.phaed.simpleclans.ui.InventoryDrawer;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCComponent;
import net.sacredlabyrinth.phaed.simpleclans.ui.menus.HybridMenuFrame;
import net.sacredlabyrinth.phaed.simpleclans.ui.menus.MenuContext;
import net.sacredlabyrinth.phaed.simpleclans.utils.Paginator;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

public class LanguageSelectorFrame extends HybridMenuFrame {

    private final ClanPlayer clanPlayer;
    private final SimpleClans plugin;
    private final Paginator paginator;
    private final List<Locale> languages;

    public LanguageSelectorFrame(@Nullable net.sacredlabyrinth.phaed.simpleclans.ui.SCFrame parent, @NotNull Player viewer) {
        super(parent, viewer, "language-selector", SimpleClans.getInstance().getMenuManager().createViewerContext(viewer));
        plugin = SimpleClans.getInstance();
        clanPlayer = plugin.getClanManager().getCreateClanPlayer(viewer.getUniqueId());
        languages = LanguageResource.getAvailableLocales();
        paginator = new Paginator(Components.LIST_PAGE_SIZE, languages);
        Locale locale = clanPlayer.getLocale() != null ? clanPlayer.getLocale() : plugin.getSettingsManager().getLanguage();
        context.putPlaceholder("current_language", locale.toLanguageTag());
    }

    @Override
    public void createComponents() {
        Components.addListControls(this, this::previousPage, this::nextPage, paginator, getViewer());
        for (int i = paginator.getMinIndex(); paginator.isValidIndex(i); i++) {
            int slot = Components.getListSlot(paginator, i);
            Locale locale = languages.get(i);
            MenuContext entryContext = context.copy();
            entryContext.putPlaceholder("locale_name", locale.toLanguageTag().replace("-", "_"));
            entryContext.putPlaceholder("locale_id", locale.toLanguageTag());
            entryContext.putPlaceholder("translation_percent", String.valueOf(LanguageResource.getTranslationStatus(locale)));
            SCComponent component = menuManager.getComponentFactory()
                    .buildTemplate(menu(), "locale_entry", slot, this, getViewer(), entryContext);
            if (component == null) {
                continue;
            }
            component.setListener(ClickType.LEFT, () -> {
                clanPlayer.setLocale(locale);
                ClanStateMutationBridge.runBlocking(plugin, ClanStateMutationBridge.applyUpdatePlayer(plugin, clanPlayer));
                InventoryDrawer.open(this);
            });
            if (!locale.equals(Locale.ENGLISH)) {
                component.setListener(ClickType.RIGHT, () -> {
                    getViewer().sendMessage(menuManager.getPlaceholderResolver().resolve(
                            menuManager.getCommon("click-to-help-translating").replace("{url}", getCrowdinLink(locale)),
                            getViewer(), entryContext));
                    getViewer().closeInventory();
                });
            }
            add(component);
        }
    }

    private String getCrowdinLink(@NotNull Locale locale) {
        String base = "https://crowdin.com/project/simpleclans/";
        if (locale.equals(new Locale("uk", "UA"))) {
            return base + "uk";
        }
        if (locale.getLanguage().equalsIgnoreCase(locale.getCountry())) {
            return base + locale.getLanguage();
        }
        return base + locale.toLanguageTag();
    }

    private void previousPage() {
        if (paginator.previousPage()) {
            InventoryDrawer.open(this);
        }
    }

    private void nextPage() {
        if (paginator.nextPage()) {
            InventoryDrawer.open(this);
        }
    }
}
