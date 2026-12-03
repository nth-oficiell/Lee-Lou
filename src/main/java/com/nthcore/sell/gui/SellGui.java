package com.nthcore.sell.gui;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Items;
import com.nthcore.core.Text;
import com.nthcore.gui.Gui;
import com.nthcore.sell.SellResult;
import com.nthcore.sell.SellService;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Menu de vente : le joueur depose ses objets dans les 45 premiers slots,
 * objet par objet, par glisser, ou d'un coup avec Maj + clic / "Tout deposer".
 * La fermeture de l'inventaire declenche TOUJOURS la vente, confirmee ou non,
 * afin qu'aucun objet ne soit perdu. Le traitement est idempotent.
 */
public final class SellGui extends Gui {

    private static final int INPUT_SLOTS = 45;

    private final SellService service;
    private boolean processed;

    public SellGui(NTHCore plugin, SellService service, Player player) {
        super(plugin, player);
        this.service = service;
    }

    @Override
    public String title() {
        return "&8» &a&lVente rapide";
    }

    @Override
    public int rows() {
        return 6;
    }

    @Override
    public void render() {
        for (int slot = 45; slot < 54; slot++) {
            set(slot, Items.filler(Material.BLACK_STAINED_GLASS_PANE));
        }
        set(45, Items.of(Material.HOPPER, "&a&lDepot",
                List.of("&7Depose ici les objets a vendre.",
                        "&7Tous les objets sont repris.",
                        "&7Maj + clic : depose la pile d'un coup.",
                        "&7Garde clique : glisse ton inventaire.",
                        "",
                        "&8Tout est vendu a la fermeture.")));
        set(47, Items.of(Material.CHEST, "&b&lTout deposer",
                        List.of("&7Depose tous les objets vendables",
                                "&7de ton inventaire d'un coup.",
                                "",
                                "&eClic pour tout deposer"),
                        1, true),
                event -> {
                    Fx.click(player);
                    depositAll();
                    scheduleUpdate();
                });
        updateTotal();
        closeButton(53);
    }

    @Override
    public boolean allowsInput() {
        return true;
    }

    @Override
    protected boolean isInputSlot(int rawSlot) {
        return rawSlot >= 0 && rawSlot < INPUT_SLOTS;
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        // Maj + clic depuis l'inventaire du joueur : on deplace nous-memes la
        // pile dans la zone de depot pour ne jamais toucher aux boutons.
        if (event.getClickedInventory() != null
                && !event.getClickedInventory().equals(getInventory())
                && event.isShiftClick()) {
            event.setCancelled(true);
            if (event.getCurrentItem() == null || event.getCurrentItem().getType().isAir()) {
                return;
            }
            int moved = deposit(event.getCurrentItem());
            if (moved > 0) {
                int left = event.getCurrentItem().getAmount() - moved;
                if (left <= 0) {
                    event.setCurrentItem(null);
                } else {
                    ItemStack rest = event.getCurrentItem().clone();
                    rest.setAmount(left);
                    event.setCurrentItem(rest);
                }
                Fx.click(player);
                scheduleUpdate();
            }
            return;
        }
        super.handleClick(event);
    }

    @Override
    protected void onInputChange(InventoryClickEvent event) {
        scheduleUpdate();
    }

    @Override
    public void handleDrag(InventoryDragEvent event) {
        super.handleDrag(event);
        if (!event.isCancelled()) {
            scheduleUpdate();
        }
    }

    private void scheduleUpdate() {
        if (!isOpen()) {
            return;
        }
        plugin.later(this::updateTotal, 1L);
    }

    /** Deplace une pile dans la zone de depot, retourne la quantite deplacee. */
    private int deposit(ItemStack stack) {
        Inventory inventory = getInventory();
        if (inventory == null || stack == null || stack.getType().isAir()) {
            return 0;
        }
        int max = Math.max(1, stack.getMaxStackSize());
        int remaining = stack.getAmount();

        for (int slot = 0; slot < INPUT_SLOTS && remaining > 0; slot++) {
            ItemStack current = inventory.getItem(slot);
            if (current == null || current.getType().isAir() || !current.isSimilar(stack)) {
                continue;
            }
            int space = max - current.getAmount();
            if (space <= 0) {
                continue;
            }
            int add = Math.min(space, remaining);
            ItemStack merged = current.clone();
            merged.setAmount(current.getAmount() + add);
            inventory.setItem(slot, merged);
            remaining -= add;
        }
        for (int slot = 0; slot < INPUT_SLOTS && remaining > 0; slot++) {
            ItemStack current = inventory.getItem(slot);
            if (current != null && !current.getType().isAir()) {
                continue;
            }
            int add = Math.min(max, remaining);
            ItemStack placed = stack.clone();
            placed.setAmount(add);
            inventory.setItem(slot, placed);
            remaining -= add;
        }
        return stack.getAmount() - remaining;
    }

    /** Depose tout ce qui est vendable depuis l'inventaire du joueur. */
    private void depositAll() {
        Inventory inventory = player.getInventory();
        int moved = 0;
        for (int slot = 0; slot < 36; slot++) {
            ItemStack current = inventory.getItem(slot);
            if (current == null || current.getType().isAir() || Items.isMenuItem(current)) {
                continue;
            }
            if (!service.canSell(current)) {
                continue;
            }
            int amount = deposit(current);
            if (amount <= 0) {
                continue;
            }
            moved += amount;
            int left = current.getAmount() - amount;
            if (left <= 0) {
                inventory.setItem(slot, null);
            } else {
                ItemStack rest = current.clone();
                rest.setAmount(left);
                inventory.setItem(slot, rest);
            }
        }
        if (moved <= 0) {
            plugin.msg().send(player, "sell.empty");
            Fx.error(player);
        }
    }

    private void updateTotal() {
        if (!isOpen() || getInventory() == null) {
            return;
        }
        long total = 0L;
        int items = 0;
        for (int slot = 0; slot < INPUT_SLOTS; slot++) {
            ItemStack stack = getInventory().getItem(slot);
            if (stack == null || stack.getType().isAir()) {
                continue;
            }
            total += service.estimate(stack);
            items += stack.getAmount();
        }
        set(49, Items.of(Material.EMERALD, "&e&lTotal estime", List.of(
                "&7Objets : &f" + items,
                "&7Montant : &e" + Text.money(total),
                "",
                "&7Les commandes /orders sont prises",
                "&7en priorite si elles rapportent plus.")));
        set(51, Items.glowButton(Material.LIME_CONCRETE, "&a&lConfirmer la vente", List.of(
                        "&7Vendre &f" + items + " &7objet(s).",
                        "&7Montant : &e" + Text.money(total),
                        "",
                        "&aClic pour valider")),
                event -> {
                    Fx.click(player);
                    sellNow();
                    player.closeInventory();
                });
    }

    @Override
    public void handleClose(InventoryCloseEvent event) {
        if (!processed) {
            sellNow();
        }
        super.handleClose(event);
    }

    /** Vend tout le contenu du GUI, une seule fois. */
    private void sellNow() {
        if (processed) {
            return;
        }
        processed = true;
        Inventory inventory = getInventory();
        if (inventory == null) {
            return;
        }
        List<ItemStack> stacks = new ArrayList<>();
        for (int slot = 0; slot < INPUT_SLOTS; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack != null && !stack.getType().isAir()) {
                stacks.add(stack.clone());
                inventory.setItem(slot, null);
            }
        }
        if (stacks.isEmpty()) {
            plugin.msg().send(player, "sell.empty");
            return;
        }
        SellResult result;
        try {
            result = service.sell(player, stacks);
        } catch (RuntimeException e) {
            plugin.getLogger().warning("Vente impossible : " + e.getMessage());
            Items.give(player, stacks);
            plugin.msg().send(player, "general.database-error");
            Fx.error(player);
            return;
        }
        Items.give(player, result.returned());
        if (result.items() > 0) {
            Fx.money(player);
            plugin.msg().send(player, "sell.sold-on-close",
                    "amount", Text.money(result.earned()),
                    "items", result.items());
        } else {
            Fx.error(player);
            plugin.msg().send(player, "sell.no-eligible");
        }
        if (result.orderEarned() > 0) {
            plugin.msg().send(player, "sell.order-bonus", "amount", Text.money(result.orderEarned()));
        }
        if (result.tax() > 0) {
            plugin.msg().sendRaw(player, plugin.msg().prefix() + "&8Taxe de vente : &7" + Text.money(result.tax()));
        }
    }
}
