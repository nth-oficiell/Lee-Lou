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
import java.util.Locale;

/**
 * Editeur de kit en jeu : objets, nom, icone, description, position, cooldown, role et permission.
 * Disposition compacte (5 lignes) : reglages en ligne 0, 21 objets en lignes 1 a 3,
 * resume et actions centres en ligne 4.
 */
public final class KitEditGui extends Gui {

    /** 21 emplacements d'objets (lignes 1 a 3, colonnes 1 a 7). */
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
        return 5;
    }

    @Override
    public void render() {
        frame();

        // Rangee 0 : reglages du kit (7 boutons centres).
        int[] settings = centeredSlots(0, 7);
        set(settings[0], Items.button(Material.NAME_TAG, "&b&lNom",
                        List.of("&7Actuel : &f" + Text.plain(kit.name()))),
                event -> {
                    Fx.click(player);
                    plugin.input().ask(player, "Nouveau nom du kit ? (codes couleur & acceptes)", input -> {
                        String name = input.trim();
                        if (name.isEmpty()) {
                            new KitEditGui(plugin, service, player, kit).open();
                            return;
                        }
                        kit = service.withName(kit, Text.color(name));
                        service.update(kit);
                        plugin.msg().send(player, "kits.edit.name", "name", Text.plain(kit.name()));
                        new KitEditGui(plugin, service, player, kit).open();
                    });
                });
        set(settings[1], Items.of(kit.icon(), "&e&lIcone",
                        List.of("&7Actuelle : &f" + Text.niceMaterial(kit.icon().name()),
                                "&7Tiens un objet en main puis clique")),
                event -> {
                    Fx.click(player);
                    ItemStack hand = player.getInventory().getItemInMainHand();
                    if (hand == null || hand.getType().isAir() || !hand.getType().isItem()) {
                        plugin.msg().send(player, "kits.edit.icon-empty");
                        Fx.error(player);
                        return;
                    }
                    kit = service.withIcon(kit, hand.getType());
                    service.update(kit);
                    plugin.msg().send(player, "kits.edit.icon", "icon", Text.niceMaterial(hand.getType().name()));
                    new KitEditGui(plugin, service, player, kit).open();
                });
        set(settings[2], Items.button(Material.BOOK, "&6&lDescription",
                        List.of("&7Lignes : &f" + kit.description().size(),
                                "&7Separees par &f|&7, &f- &7pour effacer")),
                event -> {
                    Fx.click(player);
                    plugin.input().ask(player, "Description du kit (lignes separees par |, ou - pour effacer) ?", input -> {
                        List<String> lines = new ArrayList<>();
                        if (!input.trim().equals("-")) {
                            for (String part : input.split("\\|")) {
                                String line = part.trim();
                                if (!line.isEmpty()) {
                                    lines.add(line);
                                }
                            }
                        }
                        kit = service.withDescription(kit, List.copyOf(lines));
                        service.update(kit);
                        plugin.msg().send(player, "kits.edit.description", "lines", lines.size());
                        new KitEditGui(plugin, service, player, kit).open();
                    });
                });
        set(settings[3], Items.button(Material.OAK_SIGN, "&d&lPosition",
                        List.of("&7Slot : &f" + kit.slot(), "&7Entre 0 et 44")),
                event -> {
                    Fx.click(player);
                    plugin.input().ask(player, "Position du kit dans le menu (0 a 44) ?", input -> {
                        try {
                            int slot = Integer.parseInt(input.trim());
                            if (slot < 0 || slot > 44) {
                                throw new NumberFormatException("hors limites");
                            }
                            kit = service.withSlot(kit, slot);
                            service.update(kit);
                            plugin.msg().send(player, "kits.edit.slot", "slot", slot);
                            new KitEditGui(plugin, service, player, kit).open();
                        } catch (NumberFormatException e) {
                            plugin.msg().send(player, "kits.edit.slot-usage");
                            new KitEditGui(plugin, service, player, kit).open();
                        }
                    });
                });
        set(settings[4], Items.button(Material.CLOCK, "&e&lCooldown",
                        List.of("&7Actuel : &f" + Text.duration(kit.cooldownMillis()))),
                event -> {
                    Fx.click(player);
                    plugin.input().ask(player, "Nouveau cooldown ? (ex: 12h, 30m, 1j)", input -> {
                        try {
                            long millis = Text.parseDuration(input);
                            kit = service.withCooldown(kit, millis);
                            service.update(kit);
                            plugin.msg().send(player, "kits.edit.cooldown", "time", Text.duration(kit.cooldownMillis()));
                            new KitEditGui(plugin, service, player, kit).open();
                        } catch (IllegalArgumentException e) {
                            plugin.msg().send(player, "general.usage", "usage", "/kit edit (duree : 12h, 30m, 1j)");
                            new KitEditGui(plugin, service, player, kit).open();
                        }
                    });
                });
        set(settings[5], Items.button(Material.DIAMOND, "&d&lRole",
                        List.of("&7Actuel : &f" + (kit.role() == null || kit.role().isBlank() ? "aucun" : kit.role()),
                                "&7Tape &faucun&7 pour retirer")),
                event -> {
                    Fx.click(player);
                    plugin.input().ask(player, "Role qui debloque ce kit ? (ex: vip, ou aucun)", input -> {
                        String role = input.trim().toLowerCase(Locale.ROOT);
                        if (role.equals("aucun") || role.equals("none") || role.equals("-")) {
                            kit = service.withRole(kit, null);
                            service.update(kit);
                            plugin.msg().send(player, "kits.edit.role-removed");
                            new KitEditGui(plugin, service, player, kit).open();
                            return;
                        }
                        if (!service.roleExists(role)) {
                            plugin.msg().send(player, "kits.edit.role-not-found", "role", role);
                            Fx.error(player);
                            new KitEditGui(plugin, service, player, kit).open();
                            return;
                        }
                        kit = service.withRole(kit, role);
                        service.update(kit);
                        plugin.msg().send(player, "kits.edit.role", "role", role);
                        new KitEditGui(plugin, service, player, kit).open();
                    });
                });
        set(settings[6], Items.button(Material.PAPER, "&b&lPermission",
                        List.of("&7Actuelle : &f" + (kit.permission() == null || kit.permission().isBlank() ? "aucune" : kit.permission()),
                                "&7Tape &faucun&7 pour retirer")),
                event -> {
                    Fx.click(player);
                    plugin.input().ask(player, "Permission requise pour ce kit ? (ou aucun)", input -> {
                        String permission = input.trim();
                        if (permission.equalsIgnoreCase("aucun") || permission.equalsIgnoreCase("none") || permission.equals("-")) {
                            kit = service.withPermission(kit, "");
                            service.update(kit);
                            plugin.msg().send(player, "kits.edit.permission-removed");
                            new KitEditGui(plugin, service, player, kit).open();
                            return;
                        }
                        if (!permission.matches("[A-Za-z0-9_.-]+")) {
                            plugin.msg().send(player, "kits.edit.permission-usage");
                            Fx.error(player);
                            new KitEditGui(plugin, service, player, kit).open();
                            return;
                        }
                        kit = service.withPermission(kit, permission);
                        service.update(kit);
                        plugin.msg().send(player, "kits.edit.permission", "permission", permission);
                        new KitEditGui(plugin, service, player, kit).open();
                    });
                });

        // Lignes 1 a 3 : objets du kit (clic pour retirer).
        int index = 0;
        for (ItemStack item : kit.items()) {
            if (index >= SLOTS.length) {
                break;
            }
            final int itemIndex = index;
            set(SLOTS[index], item.clone(), event -> {
                Fx.click(player);
                List<ItemStack> items = new ArrayList<>(kit.items());
                ItemStack removed = items.remove(itemIndex);
                kit = service.withItems(kit, items);
                service.update(kit);
                plugin.msg().send(player, "kits.edit.removed", "item", Items.displayName(removed));
                refresh();
            });
            index++;
        }

        // Rangee 4 : resume et actions (6 boutons centres).
        int[] footer = centeredSlots(4, 6);
        set(footer[0], Items.of(kit.icon(), kit.name(), List.of(
                "&7Objets : &f" + kit.items().size() + "&7/&f" + KitService.MAX_ITEMS,
                "&7Cooldown : &f" + Text.duration(kit.cooldownMillis()),
                "&7Role : &f" + (kit.role() == null || kit.role().isBlank() ? "aucun" : kit.role()),
                "&7Permission : &f" + (kit.permission() == null || kit.permission().isBlank() ? "aucune" : kit.permission()))));
        set(footer[1], Items.button(Material.LIME_DYE, "&a&lAjouter l'objet en main",
                        List.of("&7Ajoute l'objet tenu en main au kit.")),
                event -> {
                    Fx.click(player);
                    ItemStack hand = player.getInventory().getItemInMainHand();
                    if (hand == null || hand.getType().isAir()) {
                        plugin.msg().send(player, "kits.edit.hand-empty");
                        Fx.error(player);
                        return;
                    }
                    if (kit.items().size() >= KitService.MAX_ITEMS) {
                        plugin.msg().send(player, "kits.edit.full");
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
        set(footer[2], Items.button(Material.CHEST, "&a&lAppliquer mon inventaire",
                        List.of("&7Remplace le contenu par ton inventaire.",
                                "&7Maximum : &f" + KitService.MAX_ITEMS + " &7objets")),
                event -> {
                    Fx.click(player);
                    List<ItemStack> snapshot = service.snapshot(player);
                    if (snapshot.isEmpty()) {
                        plugin.msg().send(player, "kits.edit.apply-empty");
                        Fx.error(player);
                        return;
                    }
                    if (snapshot.size() > KitService.MAX_ITEMS) {
                        plugin.msg().send(player, "kits.edit.apply-too-many",
                                "count", snapshot.size(), "max", KitService.MAX_ITEMS);
                        Fx.error(player);
                        return;
                    }
                    kit = service.withItems(kit, snapshot);
                    service.update(kit);
                    plugin.msg().send(player, "kits.edit.applied", "count", snapshot.size());
                    Fx.success(player);
                    refresh();
                });
        set(footer[3], Items.button(Material.ENDER_CHEST, "&e&lPrendre le kit",
                        List.of("&7Te donne les objets du kit a modifier.")),
                event -> {
                    Fx.click(player);
                    if (!service.hasRoom(player, kit)) {
                        plugin.msg().send(player, "kits.edit.no-space");
                        Fx.error(player);
                        return;
                    }
                    for (ItemStack item : kit.items()) {
                        Items.give(player, item.clone());
                    }
                    plugin.msg().send(player, "kits.edit.given", "count", kit.items().size(), "kit", kit.id());
                    Fx.success(player);
                    // Ferme le menu pour que l'admin puisse editer son inventaire.
                    player.closeInventory();
                });
        backButton(footer[4], () -> new KitGui(plugin, service, player));
        closeButton(footer[5]);
    }

}
