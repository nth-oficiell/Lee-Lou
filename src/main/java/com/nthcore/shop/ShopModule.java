package com.nthcore.shop;

import com.nthcore.NTHCore;
import com.nthcore.core.Module;
import com.nthcore.core.ShopBridge;
import com.nthcore.shop.command.ShopCommand;
import com.nthcore.shop.gui.ShopMainGui;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;

/** Module boutique : catalogue, prix et interface d'achat. */
public final class ShopModule implements Module, Listener, ShopBridge {

    private final NTHCore plugin;
    private PriceService prices;
    private ShopService service;

    public ShopModule(NTHCore plugin) {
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
    }

    @Override
    public void disable() {
    }

    @Override
    public void reload() {
        if (prices != null) {
            prices.reload();
        }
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

    public void openMain(Player player) {
        new ShopMainGui(plugin, this, player).open();
    }

    public void openCategory(Player player, String categoryId) {
        if (prices.category(categoryId) == null) {
            openMain(player);
            return;
        }
        new com.nthcore.shop.gui.ShopCategoryGui(plugin, this, player, prices.category(categoryId)).open();
    }

    public void openEdit(Player player) {
        new com.nthcore.shop.gui.ShopEditGui(plugin, this, player).open();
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
