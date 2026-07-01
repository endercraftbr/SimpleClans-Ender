package net.sacredlabyrinth.phaed.simpleclans.ui.menus;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;
import java.util.Map;

public final class MenuItemDefinition {

    private final int slot;
    private final @NotNull String material;
    private final int amount;
    private final int customModelData;
    private final boolean glow;
    private final boolean hideAttributes;
    private final @Nullable String displayName;
    private final @NotNull List<String> lore;
    private final @NotNull List<String> conditions;
    private final @Nullable String lorePermission;
    private final @Nullable String dynamicLore;
    private final @NotNull Map<String, MenuClickBinding> clickBindings;

    public MenuItemDefinition(int slot, @NotNull String material, int amount, int customModelData,
                              boolean glow, boolean hideAttributes, @Nullable String displayName,
                              @NotNull List<String> lore, @NotNull List<String> conditions,
                              @Nullable String lorePermission, @Nullable String dynamicLore,
                              @NotNull Map<String, MenuClickBinding> clickBindings) {
        this.slot = slot;
        this.material = material;
        this.amount = amount;
        this.customModelData = customModelData;
        this.glow = glow;
        this.hideAttributes = hideAttributes;
        this.displayName = displayName;
        this.lore = lore;
        this.conditions = conditions;
        this.lorePermission = lorePermission;
        this.dynamicLore = dynamicLore;
        this.clickBindings = clickBindings;
    }

    public int getSlot() {
        return slot;
    }

    @NotNull
    public String getMaterial() {
        return material;
    }

    public int getAmount() {
        return amount;
    }

    public int getCustomModelData() {
        return customModelData;
    }

    public boolean isGlow() {
        return glow;
    }

    public boolean isHideAttributes() {
        return hideAttributes;
    }

    @Nullable
    public String getDisplayName() {
        return displayName;
    }

    @NotNull
    public List<String> lore() {
        return Collections.unmodifiableList(lore);
    }

    @NotNull
    public List<String> conditions() {
        return Collections.unmodifiableList(conditions);
    }

    @Nullable
    public String getLorePermission() {
        return lorePermission;
    }

    @Nullable
    public String getDynamicLore() {
        return dynamicLore;
    }

    @NotNull
    public Map<String, MenuClickBinding> clickBindings() {
        return Collections.unmodifiableMap(clickBindings);
    }
}
