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

/** Editeur de kit en jeu : objets, nom, icone, description, position, cooldown, role et permission. */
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
        List<String> info = new ArrayList<>();
        info.add("&7Nom : &f" + Text.plain(kit.name()));
        info.add("&7Cooldown : &f" + Text.duration(kit.cooldownMillis()));
        info.add("&7Role : &f" + (kit.role() == null || kit.role().isBlank() ? "aucun" : kit.role()));
        info.add("&7Permission : &f" + (kit.permission() == null || kit.permission().isBlank() ? "aucune" : kit.permission()));
        info.add("&7Objets : &f" + kit.items().size() + "&7/&f" + KitService.MAX_ITEMS);
        info.add("");
        info.add("&eClic sur un objet pour le retirer");
        info.add("&ePrends le kit, modifie-le sur toi,");
        info.add("&epuis rouvre /kit edit et applique ton inventaire.");
        set(4, Items.of(kit.icon(), kit.name(), info));

        int index = 0;
        for (ItemStack item : kit.items()) {
            if (index >= SLOTS.length) {
                break;
            }
            final ItemStack display = item.clone();
            set(SLOTS[index], display, event -> {
                Fx.click(player);
                List<ItemStack> items = new ArrayList<>(kit.items());
                int removeIndex = indexOf(items, display);
                if (removeIndex >= 0) {
                    ItemStack removed = items.remove(removeIndex);
                    kit = service.withItems(kit, items);
                    service.update(kit);
                    plugin.msg().send(player, "kits.edit.removed", "item", Items.displayName(removed));
                }
                refresh();
            });
            index++;
        }

        // Reglages du kit (rangee 4).
        set(37, Items.button(Material.NAME_TAG, "&b&lNom",
                        List.of("&7Actuel : &f" + Text.plain(kit.name()), "", "&eClic pour modifier")),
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
        set(38, Items.of(kit.icon(), "&e&lIcone",
                        List.of("&7Actuelle : &f" + Text.niceMaterial(kit.icon().name()), "",
                                "&eTiens un objet en main", "&epuis clique pour le definir")),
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
        set(39, Items.button(Material.BOOK, "&6&lDescription",
                        List.of("&7Lignes : &f" + kit.description().size(), "",
                                "&eClic pour modifier", "&8Separe les lignes par |", "&8Tape - pour tout effacer")),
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
        set(40, Items.button(Material.OAK_SIGN, "&d&lPosition",
                        List.of("&7Slot : &f" + kit.slot(), "", "&eClic pour modifier", "&8Entre 0 et 44")),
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
        set(41, Items.button(Material.CLOCK, "&e&lCooldown",
                        List.of("&7Actuel : &f" + Text.duration(kit.cooldownMillis()), "", "&eClic pour modifier")),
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
        set(42, Items.button(Material.DIAMOND, "&d&lRole",
                        List.of("&7Actuel : &f" + (kit.role() == null || kit.role().isBlank() ? "aucun" : kit.role()),
                                "&7Tape &faucun&7 pour retirer le role.", "", "&eClic pour modifier")),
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
        set(43, Items.button(Material.PAPER, "&b&lPermission",
                        List.of("&7Actuelle : &f" + (kit.permission() == null || kit.permission().isBlank() ? "aucune" : kit.permission()),
                                "&7Tape &faucun&7 pour retirer la permission.", "", "&eClic pour modifier")),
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
        set(47, Items.button(Material.CHEST, "&a&lAppliquer mon inventaire",
                        List.of("&7Definit le contenu du kit avec",
                                "&7les objets que tu portes et ton inventaire.",
                                "&7Maximum : &f" + KitService.MAX_ITEMS + " &7objets.",
                                "",
                                "&eClic pour appliquer")),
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
        set(48, Items.button(Material.ENDER_CHEST, "&e&lPrendre le kit",
                        List.of("&7Te donne les objets actuels du kit",
                                "&7pour que tu puisses les modifier.",
                                "",
                                "&eClic pour prendre")),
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
