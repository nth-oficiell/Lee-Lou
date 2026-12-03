package com.nthcore.orders.gui;

import com.nthcore.NTHCore;
import com.nthcore.core.Items;
import com.nthcore.core.Text;
import com.nthcore.gui.PaginatedGui;
import com.nthcore.model.MarketHistory;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/** Historique des remplissages de commandes. */
public final class OrderHistoryGui extends PaginatedGui<MarketHistory> {

    public OrderHistoryGui(NTHCore plugin, Player player) {
        super(plugin, player);
        setEntries(plugin.marketDao().orderHistory(player.getUniqueId(), 200));
    }

    @Override
    public String title() {
        return "&8» &d&lHistorique des commandes";
    }

    @Override
    protected String emptyLabel() {
        return "Aucune transaction enregistree.";
    }

    @Override
    protected ItemStack entryItem(MarketHistory entry) {
        Material material = Material.matchMaterial(entry.material() == null ? "" : entry.material());
        return Items.of(material == null ? Material.PAPER : material,
                "&f" + Text.niceMaterial(entry.material() == null ? "objet" : entry.material()),
                List.of(
                        "&8Transaction #" + entry.id(),
                        "",
                        "&7Quantité : &f" + entry.amount(),
                        "&7Montant : &a" + Text.money(entry.total()),
                        "&7Avec : &b" + (entry.other() == null ? "-" : entry.other()),
                        "&7Date : &8" + Text.date(entry.created())));
    }

    @Override
    protected void renderFooter() {
        set(47, Items.button(Material.DROPPER, "&d&lCommandes",
                        List.of("&7Retourner au marche des commandes.")),
                event -> player.performCommand("orders"));
        backToMenu(46);
    }
}
