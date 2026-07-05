package net.sacredlabyrinth.phaed.simpleclans.ui.menus;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class MenuDefinition {

    private final @NotNull String id;
    private final @NotNull String title;
    private final int size;
    private final boolean listControls;
    private final @NotNull Map<String, MenuItemDefinition> items;
    private final @NotNull Map<String, MenuItemDefinition> templates;
    private final @NotNull Map<String, String> rewardLore;

    public MenuDefinition(@NotNull String id, @NotNull String title, int size, boolean listControls,
                          @NotNull Map<String, MenuItemDefinition> items,
                          @NotNull Map<String, MenuItemDefinition> templates,
                          @NotNull Map<String, String> rewardLore) {
        this.id = id;
        this.title = title;
        this.size = size;
        this.listControls = listControls;
        this.items = items;
        this.templates = templates;
        this.rewardLore = rewardLore;
    }

    @NotNull
    public String getId() {
        return id;
    }

    @NotNull
    public String getTitle() {
        return title;
    }

    public int getSize() {
        return size;
    }

    public boolean hasListControls() {
        return listControls;
    }

    @NotNull
    public Map<String, MenuItemDefinition> getItems() {
        return Collections.unmodifiableMap(items);
    }

    @NotNull
    public Map<String, MenuItemDefinition> getTemplates() {
        return Collections.unmodifiableMap(templates);
    }

    @Nullable
    public MenuItemDefinition getItem(@NotNull String key) {
        return items.get(key);
    }

    @Nullable
    public MenuItemDefinition getTemplate(@NotNull String key) {
        return templates.get(key);
    }

    @NotNull
    public Map<String, String> getRewardLore() {
        return Collections.unmodifiableMap(rewardLore);
    }

    @NotNull
    public Map<String, MenuItemDefinition> getFixedItems() {
        Map<String, MenuItemDefinition> fixed = new LinkedHashMap<>();
        for (Map.Entry<String, MenuItemDefinition> entry : items.entrySet()) {
            if (entry.getValue().getSlot() >= 0) {
                fixed.put(entry.getKey(), entry.getValue());
            }
        }
        return fixed;
    }
}
