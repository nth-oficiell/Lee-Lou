package com.churos.shop;

import com.churos.ChurosSMP;
import com.churos.core.Module;
import com.churos.core.ShopBridge;
import com.churos.shop.command.ShopCommand;
import com.churos.shop.gui.ShopMainGui;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.scheduler.BukkitTask;

/** Module boutique : catalogue, prix et interface d'achat. */
public final class ShopModule implements Module, Listener, ShopBridge {

    private final ChurosSMP plugin;
    private PriceService prices;
    private ShopService service;
    private BukkitTask saveTask;

    public ShopModule(ChurosSMP plugin) {
        this.plugin = plugin;
    }

    @Override
    public String id() {
        return "shop";
    }

    @Override
    public void enable() {
        this.prices = new PriceService(plugin);
        this.service = new ShopService(plugin, prices);
        plugin.command("shop", new ShopCommand(plugin, this));
        scheduleSave();
    }

    @Override
    public void disable() {
        if (saveTask != null) {
            saveTask.cancel();
            saveTask = null;
        }
        if (prices != null) {
            prices.saveDynamics();
        }
    }

    @Override
    public void reload() {
        if (prices != null) {
            prices.reload();
        }
        scheduleSave();
    }

    /** Sauvegarde periodique de l'economie dynamique (market.yml). */
    private void scheduleSave() {
        if (saveTask != null) {
            saveTask.cancel();
            saveTask = null;
        }
        long seconds = Math.max(10, plugin.cfg().shop().integer("settings.dynamic.save-interval-seconds", 60));
        saveTask = Bukkit.getScheduler().runTaskTimerAsynchronously(plugin,
                () -> {
                    if (prices != null) {
                        prices.saveDynamics();
                    }
                }, seconds * 20L, seconds * 20L);
    }

    @Override
    public String status() {
        return prices == null ? "inactif" : prices.categories().size() + " categories";
    }

    public PriceService prices() {
        return prices;
    }

    public ShopService service() {
        return service;
    }

    /** Valeur exacte de vente pour une quantite (lots complets). */
    public long sellValue(Material material, int amount) {
        return prices.sellValue(material, amount);
    }

    /** Enregistre une vente a la boutique pour faire baisser le prix. */
    public void recordSell(Material material, int amount) {
        prices.recordSell(material, amount);
    }

    public void openMain(Player player) {
        new ShopMainGui(plugin, this, player).open();
    }

    public void openCategory(Player player, String categoryId) {
        if (prices.category(categoryId) == null) {
            openMain(player);
            return;
        }
        new com.churos.shop.gui.ShopCategoryGui(plugin, this, player, prices.category(categoryId)).open();
    }

    public void openEdit(Player player) {
        new com.churos.shop.gui.ShopEditGui(plugin, this, player).open();
    }

    public boolean setPrice(String categoryId, Material material, boolean buy, long cents) {
        return prices.updatePrice(categoryId, material, buy, cents);
    }

    // ------------------------------------------------------------ ShopBridge

    @Override
    public boolean isBuyable(Material material) {
        return prices.isBuyable(material);
    }

    @Override
    public boolean isSellable(Material material) {
        return prices.isSellable(material);
    }

    @Override
    public long buyUnit(Material material) {
        return prices.buyUnit(material);
    }

    @Override
    public long sellUnit(Material material) {
        return prices.sellUnit(material);
    }
}
