package com.churos.gui;

import com.churos.ChurosSMP;
import com.churos.core.Fx;
import com.churos.core.Items;
import com.churos.core.Text;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Menu d'inventaire commun a tout ChurosSMP : identite graphique unique,
 * boutons retour/fermer, sons, navigation et surete des clics.
 */
public abstract class Gui implements InventoryHolder {

    protected final ChurosSMP plugin;
    protected final Player player;
    private final Map<Integer, Consumer<InventoryClickEvent>> actions = new HashMap<>();
    private Inventory inventory;
    private boolean open;

    protected Gui(ChurosSMP plugin, Player player) {
        this.plugin = plugin;
        this.player = player;
    }

    public abstract String title();

    /** Nombre de lignes, de 1 a 6. */
    public abstract int rows();

    /** Remplit l'inventaire. Les clics sont associes via {@link #set(int, ItemStack, Consumer)}. */
    public abstract void render();

    public final void open() {
        this.inventory = Bukkit.createInventory(this, Math.max(9, Math.min(54, rows() * 9)), Text.color(title()));
        this.actions.clear();
        this.open = true;
        this.render();
        plugin.guis().register(this);
        player.openInventory(inventory);
        Fx.open(player);
    }

    @Override
    public final Inventory getInventory() {
        return inventory;
    }

    public final boolean isOpen() {
        return open;
    }

    protected final void set(int slot, ItemStack item) {
        set(slot, item, null);
    }

    protected final void set(int slot, ItemStack item, Consumer<InventoryClickEvent> action) {
        if (inventory == null || slot < 0 || slot >= inventory.getSize()) {
            return;
        }
        inventory.setItem(slot, item);
        if (action == null) {
            actions.remove(slot);
        } else {
            actions.put(slot, action);
        }
    }

    protected final void clear(int slot) {
        if (inventory == null || slot < 0 || slot >= inventory.getSize()) {
            return;
        }
        inventory.setItem(slot, null);
        actions.remove(slot);
    }

    /**
     * Slots d'une rangee (row) centres horizontalement pour count elements.
     * Les elements tiennent dans les colonnes 1..7 (interieur du cadre) ;
     * au-dela de 7, la rangee complete (colonnes 0..8) est utilisee.
     */
    protected static int[] centeredSlots(int row, int count) {
        if (count <= 0) {
            return new int[0];
        }
        int[] cols;
        if (count > 7) {
            int clamped = Math.min(9, count);
            int start = (9 - clamped) / 2;
            cols = new int[clamped];
            for (int i = 0; i < clamped; i++) {
                cols[i] = start + i;
            }
        } else {
            cols = switch (count) {
                case 1 -> new int[]{4};
                case 2 -> new int[]{3, 5};
                case 3 -> new int[]{2, 4, 6};
                case 4 -> new int[]{1, 3, 5, 7};
                case 5 -> new int[]{2, 3, 4, 5, 6};
                case 6 -> new int[]{1, 2, 3, 4, 5, 6};
                default -> new int[]{1, 2, 3, 4, 5, 6, 7};
            };
        }
        int[] slots = new int[cols.length];
        for (int i = 0; i < cols.length; i++) {
            slots[i] = row * 9 + cols[i];
        }
        return slots;
    }

    /** Cadre complet (bordure) avec la couleur du theme choisi par le joueur. */
    protected final void frame() {
        String theme = plugin.prefs().get(player.getUniqueId(), "theme", "bleu").toLowerCase(java.util.Locale.ROOT);
        Material pane = switch (theme) {
            case "rouge" -> Material.RED_STAINED_GLASS_PANE;
            case "or" -> Material.ORANGE_STAINED_GLASS_PANE;
            case "violet" -> Material.PURPLE_STAINED_GLASS_PANE;
            default -> Material.LIGHT_BLUE_STAINED_GLASS_PANE;
        };
        frame(Items.filler(pane));
    }

    protected final void frame(ItemStack filler) {
        if (inventory == null) {
            return;
        }
        int size = inventory.getSize();
        int rows = size / 9;
        for (int slot = 0; slot < 9; slot++) {
            if (inventory.getItem(slot) == null) {
                set(slot, filler.clone());
            }
        }
        if (rows > 1) {
            int last = (rows - 1) * 9;
            for (int slot = last; slot < size; slot++) {
                if (inventory.getItem(slot) == null) {
                    set(slot, filler.clone());
                }
            }
            for (int row = 1; row < rows - 1; row++) {
                int left = row * 9;
                int right = left + 8;
                if (inventory.getItem(left) == null) {
                    set(left, filler.clone());
                }
                if (inventory.getItem(right) == null) {
                    set(right, filler.clone());
                }
            }
        }
    }

    protected final void fillEmpty(ItemStack filler) {
        if (inventory == null) {
            return;
        }
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            if (inventory.getItem(slot) == null) {
                set(slot, filler.clone());
            }
        }
    }

    protected final void backButton(int slot, Supplier<Gui> parent) {
        set(slot, Items.button(Material.ARROW, "&e&lRetour",
                        List.of("&7Revenir au menu precedent.")),
                event -> {
                    Fx.click(player);
                    Gui gui = parent == null ? null : parent.get();
                    if (gui != null) {
                        gui.open();
                    } else {
                        player.closeInventory();
                    }
                });
    }

    protected final void closeButton(int slot) {
        set(slot, Items.button(Material.BARRIER, "&c&lFermer",
                        List.of("&7Fermer cette interface.")),
                event -> {
                    Fx.click(player);
                    player.closeInventory();
                });
    }

    protected final void backToMenu(int slot) {
        set(slot, Items.button(Material.COMPASS, "&b&lMenu principal",
                        List.of("&7Retourner au menu central.")),
                event -> {
                    Fx.click(player);
                    Gui menu = plugin.guis().menu(player);
                    if (menu != null) {
                        menu.open();
                    } else {
                        player.closeInventory();
                    }
                });
    }

    // ------------------------------------------------------------ interaction

    /** true si le joueur peut deposer/retirer des items (menu de vente). */
    public boolean allowsInput() {
        return false;
    }

    protected boolean isInputSlot(int rawSlot) {
        return false;
    }

    protected void onInputChange(InventoryClickEvent event) {
    }

    /** Appele pour les clics non mappes dans le menu. */
    protected void onClick(InventoryClickEvent event) {
    }

    public void handleClick(InventoryClickEvent event) {
        boolean top = event.getClickedInventory() != null && event.getClickedInventory().equals(inventory);
        if (!allowsInput()) {
            event.setCancelled(true);
            if (top) {
                Consumer<InventoryClickEvent> action = actions.get(event.getRawSlot());
                if (action != null) {
                    action.accept(event);
                } else {
                    onClick(event);
                }
            }
            return;
        }
        if (top) {
            Consumer<InventoryClickEvent> action = actions.get(event.getRawSlot());
            if (action != null) {
                event.setCancelled(true);
                action.accept(event);
                return;
            }
            if (!isInputSlot(event.getRawSlot())) {
                event.setCancelled(true);
                onClick(event);
                return;
            }
            onInputChange(event);
        } else {
            onInputChange(event);
        }
    }

    public void handleDrag(InventoryDragEvent event) {
        if (!allowsInput()) {
            event.setCancelled(true);
            return;
        }
        for (int raw : event.getRawSlots()) {
            if (!isInputSlot(raw)) {
                event.setCancelled(true);
                return;
            }
        }
    }

    public void handleClose(InventoryCloseEvent event) {
        this.open = false;
        plugin.guis().unregister(this);
    }

    /** Reconstruit le menu sans le fermer. */
    public void refresh() {
        if (inventory == null || !open) {
            return;
        }
        actions.clear();
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            inventory.setItem(slot, null);
        }
        render();
    }

    public boolean animated() {
        return false;
    }

    public void tick() {
    }

    public Player player() {
        return player;
    }

    public ChurosSMP plugin() {
        return plugin;
    }
}
