package net.sacredlabyrinth.phaed.simpleclans.ui.menus;

import com.cryptomorin.xseries.XMaterial;
import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCComponent;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCComponentImpl;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCFrame;
import net.sacredlabyrinth.phaed.simpleclans.ui.frames.Components;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class MenuComponentFactory {

    private final MenuManager menuManager;
    private final MenuConditionEvaluator conditionEvaluator;
    private final MenuPlaceholderResolver placeholderResolver;
    private final MenuActionExecutor actionExecutor;
    private final MenuDynamicLoreBuilder dynamicLoreBuilder;

    public MenuComponentFactory(@NotNull MenuManager menuManager, @NotNull MenuConditionEvaluator conditionEvaluator,
                                @NotNull MenuPlaceholderResolver placeholderResolver,
                                @NotNull MenuActionExecutor actionExecutor,
                                @NotNull MenuDynamicLoreBuilder dynamicLoreBuilder) {
        this.menuManager = menuManager;
        this.conditionEvaluator = conditionEvaluator;
        this.placeholderResolver = placeholderResolver;
        this.actionExecutor = actionExecutor;
        this.dynamicLoreBuilder = dynamicLoreBuilder;
    }

    public void addMenuItems(@NotNull SCFrame frame, @NotNull String menuId, @NotNull Player viewer,
                             @NotNull MenuContext context) {
        MenuDefinition menu = menuManager.getRequiredMenu(menuId);
        for (MenuItemDefinition item : menu.getItems().values()) {
            if (item.getSlot() < 0) {
                continue;
            }
            if (!conditionEvaluator.matchesAll(viewer, item.conditions())) {
                continue;
            }
            frame.add(buildComponent(item, frame, viewer, context));
        }
    }

    @Nullable
    public SCComponent buildTemplate(@NotNull MenuDefinition menu, @NotNull String templateId, int slot,
                                     @NotNull SCFrame frame, @NotNull Player viewer, @NotNull MenuContext context) {
        MenuItemDefinition template = menu.getTemplate(templateId);
        if (template == null) {
            return null;
        }
        int effectiveSlot = template.getSlot() >= 0 ? template.getSlot() : slot;
        MenuItemDefinition withSlot = new MenuItemDefinition(effectiveSlot, template.getMaterial(), template.getAmount(),
                template.getCustomModelData(), template.isGlow(), template.isHideAttributes(),
                template.getDisplayName(), template.lore(), template.conditions(), template.getLorePermission(),
                template.getDynamicLore(), template.clickBindings());
        return buildComponent(withSlot, frame, viewer, context);
    }

    @NotNull
    public SCComponent buildComponent(@NotNull MenuItemDefinition item, @NotNull SCFrame frame, @NotNull Player viewer,
                                      @NotNull MenuContext context) {
        ItemStack stack = resolveItemStack(item, viewer, context);
        List<String> lore = placeholderResolver.resolveLore(item.lore(), viewer, context);
        if (item.getDynamicLore() != null) {
            lore = dynamicLoreBuilder.build(item.getDynamicLore(), viewer, context, lore);
        }

        SCComponent component = new SCComponentImpl(
                item.getDisplayName() == null ? null : placeholderResolver.resolve(item.getDisplayName(), viewer, context),
                lore,
                stack,
                item.getSlot()
        );
        applyItemFlags(component, item);
        applyLorePermission(component, item.getLorePermission());
        applyClickBindings(component, item, frame, viewer, context);
        return component;
    }

    @NotNull
    public List<String> formatTemplateLore(@NotNull MenuDefinition menu, @NotNull String templateId,
                                           @NotNull Player viewer, @NotNull MenuContext context) {
        MenuItemDefinition template = menu.getTemplate(templateId);
        if (template == null) {
            return new ArrayList<>();
        }
        List<String> lore = placeholderResolver.resolveLore(template.lore(), viewer, context);
        if (template.getDynamicLore() != null) {
            lore = dynamicLoreBuilder.build(template.getDynamicLore(), viewer, context, lore);
        }
        return lore;
    }

    @Nullable
    public String formatTemplateName(@NotNull MenuDefinition menu, @NotNull String templateId,
                                     @NotNull Player viewer, @NotNull MenuContext context) {
        MenuItemDefinition template = menu.getTemplate(templateId);
        if (template == null || template.getDisplayName() == null) {
            return null;
        }
        return placeholderResolver.resolve(template.getDisplayName(), viewer, context);
    }

    @NotNull
    private ItemStack resolveItemStack(@NotNull MenuItemDefinition item, @NotNull Player viewer,
                                       @NotNull MenuContext context) {
        String material = placeholderResolver.resolve(item.getMaterial(), viewer, context).toUpperCase();
        ItemStack stack;
        switch (material) {
            case "CLAN_BANNER":
                stack = resolveClanBanner(context);
                break;
            case "PLAYER_HEAD":
                stack = XMaterial.PLAYER_HEAD.parseItem();
                OfflinePlayer owner = context.getTargetPlayer() != null ? context.getTargetPlayer() : viewer;
                if (stack != null) {
                    Components.setOwningPlayer(stack, owner);
                }
                break;
            default:
                XMaterial xMaterial = XMaterial.matchXMaterial(material).orElse(XMaterial.STONE);
                stack = xMaterial.parseItem();
        }
        if (stack == null) {
            stack = new ItemStack(XMaterial.STONE.parseMaterial());
        }
        stack.setAmount(Math.max(1, item.getAmount()));
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            if (item.getCustomModelData() > 0) {
                meta.setCustomModelData(item.getCustomModelData());
            }
            if (item.isGlow()) {
                meta.addEnchant(Enchantment.DURABILITY, 1, true);
                meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
            }
            if (!item.isHideAttributes()) {
                meta.removeItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            }
            stack.setItemMeta(meta);
        }
        return stack;
    }

    @NotNull
    private ItemStack resolveClanBanner(@NotNull MenuContext context) {
        Clan clan = context.getClan();
        if (clan == null) {
            ClanPlayer cp = SimpleClans.getInstance().getClanManager().getCreateClanPlayer(context.getViewer().getUniqueId());
            clan = cp.getClan();
        }
        if (clan != null && clan.getBanner() != null) {
            return clan.getBanner().clone();
        }
        ItemStack banner = XMaterial.BLACK_BANNER.parseItem();
        return banner != null ? banner : new ItemStack(XMaterial.BLACK_BANNER.parseMaterial());
    }

    private void applyItemFlags(@NotNull SCComponent component, @NotNull MenuItemDefinition item) {
        if (!item.isHideAttributes()) {
            ItemMeta meta = component.getItemMeta();
            if (meta != null) {
                meta.removeItemFlags(ItemFlag.HIDE_ATTRIBUTES);
                component.setItemMeta(meta);
            }
        }
    }

    private void applyLorePermission(@NotNull SCComponent component, @Nullable String lorePermission) {
        if (lorePermission == null || lorePermission.isEmpty()) {
            return;
        }
        Object permission = conditionEvaluator.resolvePermission(lorePermission, null);
        if (permission instanceof String) {
            component.setLorePermission((String) permission);
        } else if (permission != null) {
            component.setLorePermission((net.sacredlabyrinth.phaed.simpleclans.RankPermission) permission);
        }
    }

    private void applyClickBindings(@NotNull SCComponent component, @NotNull MenuItemDefinition item,
                                    @NotNull SCFrame frame, @NotNull Player viewer, @NotNull MenuContext context) {
        for (Map.Entry<String, MenuClickBinding> entry : item.clickBindings().entrySet()) {
            MenuClickBinding binding = entry.getValue();
            ClickType clickType = binding.getClickType();
            Object permission = conditionEvaluator.resolvePermission(binding.getPermission(), binding.getRankPermission());
            if (permission instanceof String) {
                component.setPermission(clickType, (String) permission);
            } else if (permission != null) {
                component.setPermission(clickType, (net.sacredlabyrinth.phaed.simpleclans.RankPermission) permission);
            }
            if (binding.isVerifiedOnly()) {
                component.setVerifiedOnly(clickType);
            }
            if (binding.isConfirmation()) {
                component.setConfirmationRequired(clickType);
            }
            boolean subcommandUpdate = binding.isSubcommandUpdate();
            component.setListener(clickType, () -> actionExecutor.executeAll(binding.actions(), viewer, frame, context, subcommandUpdate));
        }
    }
}
