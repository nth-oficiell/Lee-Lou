package com.churos.gui;

import com.churos.ChurosSMP;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.Function;

/** Gestionnaire central des interfaces graphiques ouvertes. */
public final class GuiManager implements Listener {

    private final ChurosSMP plugin;
    private final Set<Gui> open = new LinkedHashSet<>();
    private Function<org.bukkit.entity.Player, Gui> menuFactory;
    private BukkitTask ticker;

    public GuiManager(ChurosSMP plugin) {
        this.plugin = plugin;
    }

    public void enable() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
        ticker = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 10L);
    }

    public void disable() {
        if (ticker != null) {
            ticker.cancel();
        }
        open.clear();
        menuFactory = null;
    }

    public void menuFactory(Function<org.bukkit.entity.Player, Gui> factory) {
        this.menuFactory = factory;
    }

    public Gui menu(org.bukkit.entity.Player player) {
        return menuFactory == null ? null : menuFactory.apply(player);
    }

    public void register(Gui gui) {
        open.add(gui);
    }

    public void unregister(Gui gui) {
        open.remove(gui);
    }

    public void reload() {
        open.clear();
        for (org.bukkit.entity.Player online : Bukkit.getOnlinePlayers()) {
            online.closeInventory();
        }
    }

    private void tick() {
        if (open.isEmpty()) {
            return;
        }
        for (Gui gui : new ArrayList<>(open)) {
            if (!gui.isOpen() || !gui.player().isOnline()) {
                open.remove(gui);
                continue;
            }
            if (gui.animated()) {
                try {
                    gui.tick();
                } catch (RuntimeException e) {
                    open.remove(gui);
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onClick(InventoryClickEvent event) {
        InventoryHolder holder = event.getView().getTopInventory().getHolder();
        if (holder instanceof Gui gui) {
            gui.handleClick(event);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDrag(InventoryDragEvent event) {
        InventoryHolder holder = event.getView().getTopInventory().getHolder();
        if (holder instanceof Gui gui) {
            gui.handleDrag(event);
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        InventoryHolder holder = event.getView().getTopInventory().getHolder();
        if (holder instanceof Gui gui) {
            gui.handleClose(event);
        }
    }
}
