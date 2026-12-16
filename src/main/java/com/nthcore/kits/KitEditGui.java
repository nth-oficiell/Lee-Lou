package com.nthcore.kits;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Items;
import com.nthcore.core.Text;
import com.nthcore.gui.Gui;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Editeur de kit en jeu : ajout/retrait d'objets, cooldown, role et permission. */
public final class KitEditGui extends Gui {

    private static final int[] SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34
    };

    private final KitService service;
    private KitDef kit;

    public KitEditGui(NTHCore plugin, KitService service, Player player, KitDef kit) {
        super(plugin, player);
        this.service = service;
        this.kit = kit;
    }

    @Override
    public String title() {
        return "&8» &b&lKit &8• &f" + Text.plain(kit.name());
    }

    @Override
    public int rows() {
        return 6;
    }

    @Override
    public void render() {
        frame();
        set(4, Items.of(kit.icon(), kit.name(), List.of(
                "&7Cooldown : &f" + Text.duration(kit.cooldownMillis()),
                "&7Role : &f" + (kit.role() == null ? "aucun" : kit.role()),
                "&7Permission : &f" + kit.permission(),
                "&7Objets : &f" + kit.items().size(),
                "",
                "&eClic sur un objet pour le retirer")));
        int index = 0;
        for (ItemStack item : kit.items()) {
            if (index >= SLOTS.length) {
                break;
            }
            ItemStack display = item.clone();
            set(SLOTS[index], display, event -> {
                Fx.click(player);
                List<ItemStack> items = new ArrayList<>(kit.items());
                int removeIndex = indexOf(items, display);
                if (removeIndex >= 0) {
                    items.remove(removeIndex);
                    kit = service.withItems(kit, items);
                    service.update(kit);
                    plugin.msg().send(player, "kits.edit.removed", "item", Items.displayName(display));
                }
                refresh();
            });
            index++;
        }
        set(46, Items.button(Material.LIME_DYE, "&a&lAjouter l'objet en main",
                        List.of("&7Ajoute l'objet que tu tiens", "&7a la liste du kit.", "", "&eClic pour ajouter")),
                event -> {
                    Fx.click(player);
                    ItemStack hand = player.getInventory().getItemInMainHand();
                    if (hand == null || hand.getType().isAir()) {
                        plugin.msg().send(player, "kits.edit.hand-empty");
                        Fx.error(player);
                        return;
                    }
                    List<ItemStack> items = new ArrayList<>(kit.items());
                    items.add(hand.clone());
                    kit = service.withItems(kit, items);
                    service.update(kit);
                    plugin.msg().send(player, "kits.edit.added", "item", Items.displayName(hand));
                    refresh();
                });
        set(47, Items.button(Material.CLOCK, "&e&lCooldown",
                        List.of("&7Actuel : &f" + Text.duration(kit.cooldownMillis()), "", "&eClic pour modifier")),
                event -> {
                    Fx.click(player);
                    plugin.input().ask(player, "Nouveau cooldown ? (ex: 12h, 30m, 1j)", input -> {
                        try {
                            long millis = Text.parseDuration(input);
                            kit = service.withCooldown(kit, millis);
                            service.update(kit);
                            plugin.msg().send(player, "kits.edit.cooldown", "time", Text.duration(millis));
                            new KitEditGui(plugin, service, player, kit).open();
                        } catch (IllegalArgumentException e) {
                            plugin.msg().send(player, "general.usage", "usage", "/kit edit (duree : 12h, 30m, 1j)");
                        }
                    });
                });
        set(48, Items.button(Material.NAME_TAG, "&d&lRole",
                        List.of("&7Actuel : &f" + (kit.role() == null ? "aucun" : kit.role()),
                                "&7Tape &fannuler&7 pour retirer le role.", "", "&eClic pour modifier")),
                event -> {
                    Fx.click(player);
                    plugin.input().ask(player, "Role qui debloque ce kit ? (ex: vip, ou annuler)", input -> {
                        String role = input.trim().toLowerCase(java.util.Locale.ROOT);
                        if (role.equals("aucun") || role.equals("none")) {
                            role = "";
                        }
                        kit = service.withRole(kit, role.isBlank() ? null : role);
                        service.update(kit);
                        plugin.msg().send(player, "kits.edit.role", "role", role.isBlank() ? "aucun" : role);
                        new KitEditGui(plugin, service, player, kit).open();
                    });
                });
        set(50, Items.button(Material.PAPER, "&b&lPermission",
                        List.of("&7Actuelle : &f" + kit.permission(), "", "&eClic pour modifier")),
                event -> {
                    Fx.click(player);
                    plugin.input().ask(player, "Permission requise pour ce kit ?", input -> {
                        String permission = input.trim();
                        kit = service.withPermission(kit, permission);
                        service.update(kit);
                        plugin.msg().send(player, "kits.edit.permission", "permission", permission);
                        new KitEditGui(plugin, service, player, kit).open();
                    });
                });
        backButton(45, () -> new KitGui(plugin, service, player));
        closeButton(49);
    }

    private static int indexOf(List<ItemStack> items, ItemStack target) {
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).isSimilar(target)) {
                return i;
            }
        }
        return -1;
    }
}
