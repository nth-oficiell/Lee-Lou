package com.nthcore.orders.gui;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Items;
import com.nthcore.core.Text;
import com.nthcore.gui.PaginatedGui;
import com.nthcore.model.MarketOrder;
import com.nthcore.orders.OrdersModule;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/** Commandes du joueur, avec annulation et remboursement. */
public final class OwnOrdersGui extends PaginatedGui<MarketOrder> {

    private final OrdersModule module;

    public OwnOrdersGui(NTHCore plugin, Player player, OrdersModule module) {
        super(plugin, player);
        this.module = module;
        reloadEntries();
    }

    public void reloadEntries() {
        setEntries(module.ownOrders(player));
    }

    @Override
    public String title() {
        return "&8» &b&lMes commandes";
    }

    @Override
    protected String emptyLabel() {
        return "Tu n'as aucune commande ouverte.";
    }

    @Override
    protected ItemStack entryItem(MarketOrder order) {
        return Items.of(order.material(), "&b" + Text.niceMaterial(order.material().name()) + " &8x" + order.remaining(),
                List.of(
                        "&7Total : &f" + order.amount() + " &8• &7Restant : &e" + order.remaining(),
                        "&7Prix unitaire : &6" + Text.money(order.unitPrice()),
                        "&7Reserve : &a" + Text.money(order.totalValue()),
                        "&7Creee le : &8" + Text.date(order.created()),
                        "&cClic pour annuler et etre rembourse"),
                1, false);
    }

    @Override
    protected void onEntryClick(MarketOrder order) {
        if (module.cancel(player, order.id())) {
            Fx.success(player);
            reloadEntries();
            refresh();
        }
    }

    @Override
    protected void renderFooter() {
        backToMenu(37);
        set(38, Items.button(Material.DROPPER, "&d&lToutes les commandes",
                        List.of("&7Voir le marche des commandes.")),
                event -> {
                    Fx.click(player);
                    module.open(player);
                });
        set(41, Items.button(Material.MAP, "&6&lHistorique",
                        List.of("&7Tes dernieres transactions.")),
                event -> {
                    Fx.click(player);
                    module.openHistory(player);
                });
    }
}
