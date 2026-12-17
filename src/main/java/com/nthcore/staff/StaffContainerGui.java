package com.nthcore.staff;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Items;
import com.nthcore.core.Text;
import com.nthcore.gui.Gui;
import com.nthcore.staffmode.StaffModeModule;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Consultation et edition en temps reel de l'inventaire ou de l'enderchest
 * d'un joueur. Les modifications sont appliquees immediatement a la cible,
 * jamais sur une copie : aucune duplication d'objets n'est possible.
 */
public final class StaffContainerGui extends Gui {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

    private final Player target;
    private final boolean ender;
    private boolean editing;
    private boolean opened;
    private int changes;

    public StaffContainerGui(NTHCore plugin, Player staff, Player target, boolean ender) {
        super(plugin, staff);
        this.target = target;
        this.ender = ender;
    }

    @Override
    public String title() {
        return plugin.msg().text(ender ? "staff.ecsee.title" : "staff.invsee.title", "player", target.getName());
    }

    @Override
    public int rows() {
        return 6;
    }

    @Override
    public void render() {
        frame();
        draw();
        if (!opened) {
            opened = true;
            log(ender ? "ouverture enderchest" : "ouverture inventaire");
        }
    }

    private void draw() {
        for (int slot = 0; slot < 45; slot++) {
            if (isMapped(slot)) {
                set(slot, getTarget(slot));
            } else if (slot >= 41 || (ender && slot >= 27)) {
                set(slot, Items.filler(Material.BLACK_STAINED_GLASS_PANE));
            }
        }
        if (canEdit()) {
            set(45, Items.of(editing ? Material.LIME_DYE : Material.GRAY_DYE,
                    editing ? "&a&lMode edition actif" : "&7&lMode edition",
                    List.of("&7Modifier l'inventaire de &f" + target.getName() + "&7.",
                            "&8Les changements sont immediats.",
                            "",
                            "&eClic pour basculer")));
        }
        set(49, Items.of(Material.BOOK, "&b&l" + target.getName(),
                List.of("&7Consultation en temps reel",
                        "&7Inventaire : " + (ender ? "enderchest" : "inventaire"),
                        "&7Mode : " + (editing ? "&aedition" : "&7lecture seule"),
                        "&7Modifications : &f" + changes)));
        set(53, Items.button(Material.BARRIER, "&c&lFermer", List.of("&7Fermer cette interface.")));
    }

    private boolean canEdit() {
        // En mode staff, l'inventaire d'un joueur reste strictement en lecture
        // seule : le staff ne peut rien y prendre.
        StaffModeModule staffMode = plugin.modules().get("staffmode", StaffModeModule.class);
        if (staffMode != null && staffMode.isInStaffMode(player)) {
            return false;
        }
        return player.hasPermission(ender ? "nthcore.ecsee.edit" : "nthcore.invsee.edit");
    }

    private boolean isMapped(int slot) {
        return ender ? slot < 27 : slot <= 40;
    }

    private ItemStack getTarget(int slot) {
        if (ender) {
            return target.getEnderChest().getItem(slot);
        }
        if (slot < 36) {
            return target.getInventory().getItem(slot);
        }
        return switch (slot) {
            case 36 -> target.getInventory().getBoots();
            case 37 -> target.getInventory().getLeggings();
            case 38 -> target.getInventory().getChestplate();
            case 39 -> target.getInventory().getHelmet();
            case 40 -> target.getInventory().getItemInOffHand();
            default -> null;
        };
    }

    private void setTarget(int slot, ItemStack item) {
        if (ender) {
            target.getEnderChest().setItem(slot, item);
            return;
        }
        if (slot < 36) {
            target.getInventory().setItem(slot, item);
            return;
        }
        switch (slot) {
            case 36 -> target.getInventory().setBoots(item);
            case 37 -> target.getInventory().setLeggings(item);
            case 38 -> target.getInventory().setChestplate(item);
            case 39 -> target.getInventory().setHelmet(item);
            case 40 -> target.getInventory().setItemInOffHand(item);
            default -> {
            }
        }
    }

    private String slotName(int slot) {
        if (ender) {
            return "enderchest #" + slot;
        }
        return switch (slot) {
            case 36 -> "bottes";
            case 37 -> "jambieres";
            case 38 -> "plastron";
            case 39 -> "casque";
            case 40 -> "main secondaire";
            default -> "inventaire #" + slot;
        };
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        event.setCancelled(true);
        boolean top = event.getClickedInventory() != null && event.getClickedInventory().equals(getInventory());
        if (!top) {
            if (!editing || !canEdit()) {
                return;
            }
            if (event.isShiftClick()) {
                // Maj-clic depuis son inventaire : tout deposer chez la cible.
                event.setCancelled(true);
                if (!target.isOnline()) {
                    plugin.msg().send(player, "staff.target-offline");
                    return;
                }
                ItemStack moving = event.getCurrentItem();
                if (moving == null || moving.getType().isAir()) {
                    return;
                }
                int wanted = moving.getAmount();
                int moved = depositIntoTarget(moving);
                if (moved > 0) {
                    moving.setAmount(wanted - moved);
                    event.setCurrentItem(moving.getAmount() <= 0 ? null : moving);
                    changes++;
                    log("depot maj-clic x" + moved + " (" + moving.getType() + ")");
                    refresh();
                } else {
                    plugin.msg().send(player, "general.no-space");
                }
                return;
            }
            event.setCancelled(false);
            return;
        }
        int slot = event.getRawSlot();
        if (slot == 53) {
            Fx.click(player);
            player.closeInventory();
            return;
        }
        if (slot == 45 && canEdit()) {
            if (!target.isOnline()) {
                plugin.msg().send(player, "staff.target-offline");
                return;
            }
            editing = !editing;
            Fx.click(player);
            plugin.msg().send(player, editing ? "staff.edit.enabled" : "staff.edit.disabled");
            refresh();
            return;
        }
        if (!editing || !canEdit() || !isMapped(slot)) {
            return;
        }
        if (!target.isOnline()) {
            plugin.msg().send(player, "staff.target-offline");
            return;
        }
        ItemStack current = getTarget(slot);
        ItemStack cursor = event.getCursor();
        if (event.isShiftClick()) {
            if (current == null || current.getType().isAir()) {
                return;
            }
            setTarget(slot, null);
            Items.give(player, current);
            changes++;
            log("retrait " + slotName(slot) + " x" + current.getAmount() + " (" + current.getType() + ")");
            refresh();
            return;
        }
        if (cursor == null || cursor.getType().isAir()) {
            if (current == null || current.getType().isAir()) {
                return;
            }
            player.setItemOnCursor(current);
            setTarget(slot, null);
            changes++;
            log("prise " + slotName(slot) + " x" + current.getAmount() + " (" + current.getType() + ")");
        } else if (current == null || current.getType().isAir()) {
            setTarget(slot, cursor);
            player.setItemOnCursor(null);
            changes++;
            log("depot " + slotName(slot) + " x" + cursor.getAmount() + " (" + cursor.getType() + ")");
        } else if (current.isSimilar(cursor)) {
            int max = current.getType().getMaxStackSize();
            int move = Math.min(cursor.getAmount(), max - current.getAmount());
            if (move > 0) {
                current.setAmount(current.getAmount() + move);
                cursor.setAmount(cursor.getAmount() - move);
                setTarget(slot, current);
                player.setItemOnCursor(cursor.getAmount() <= 0 ? null : cursor);
                changes++;
                log("fusion " + slotName(slot) + " +" + move);
            }
        } else {
            setTarget(slot, cursor);
            player.setItemOnCursor(current);
            changes++;
            log("echange " + slotName(slot));
        }
        refresh();
    }

    /** Depose le contenu d'un item dans l'inventaire ou l'enderchest de la cible. */
    private int depositIntoTarget(ItemStack source) {
        ItemStack copy = source.clone();
        int wanted = copy.getAmount();
        if (ender) {
            int left = wanted;
            for (int pass = 0; pass < 2 && left > 0; pass++) {
                for (int slot = 0; slot < 27 && left > 0; slot++) {
                    ItemStack cur = target.getEnderChest().getItem(slot);
                    if (pass == 0) {
                        if (cur == null || cur.getType().isAir() || !cur.isSimilar(copy)) {
                            continue;
                        }
                        int max = cur.getType().getMaxStackSize();
                        int move = Math.min(left, max - cur.getAmount());
                        if (move > 0) {
                            cur.setAmount(cur.getAmount() + move);
                            target.getEnderChest().setItem(slot, cur);
                            left -= move;
                        }
                    } else if (cur == null || cur.getType().isAir()) {
                        copy.setAmount(left);
                        target.getEnderChest().setItem(slot, copy);
                        left = 0;
                    }
                }
            }
            return wanted - left;
        }
        java.util.Map<Integer, ItemStack> leftover = target.getInventory().addItem(copy);
        int remaining = 0;
        for (ItemStack rest : leftover.values()) {
            remaining += rest.getAmount();
        }
        return wanted - remaining;
    }

    @Override
    public void handleDrag(InventoryDragEvent event) {
        event.setCancelled(true);
    }

    @Override
    public void handleClose(InventoryCloseEvent event) {
        ItemStack cursor = player.getItemOnCursor();
        if (cursor != null && !cursor.getType().isAir()) {
            player.setItemOnCursor(null);
            if (editing && canEdit() && target.isOnline()) {
                Items.give(target, cursor);
                changes++;
            } else {
                Items.give(player, cursor);
            }
        }
        if (changes > 0) {
            log("fermeture apres " + changes + " modification(s)");
            plugin.msg().send(player, "staff.edit.saved");
        }
        super.handleClose(event);
    }

    @Override
    public boolean animated() {
        return true;
    }

    @Override
    public void tick() {
        if (!editing && target.isOnline()) {
            draw();
        }
    }

    private void log(String action) {
        String file = plugin.cfg().main().str("moderation.staff-log-file", "staff-actions.log");
        File logFile = new File(plugin.getDataFolder(), file);
        String line = "[" + LocalDateTime.now().format(DATE) + "] " + player.getName() + " -> " + target.getName()
                + " : " + action + System.lineSeparator();
        try {
            Files.writeString(logFile.toPath(), line, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            plugin.getLogger().warning("Journalisation staff impossible : " + e.getMessage());
        }
    }
}
