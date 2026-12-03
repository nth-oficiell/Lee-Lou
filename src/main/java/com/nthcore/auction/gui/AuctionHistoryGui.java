package com.nthcore.auction.gui;

import com.nthcore.NTHCore;
import com.nthcore.core.Items;
import com.nthcore.core.Text;
import com.nthcore.gui.PaginatedGui;
import com.nthcore.model.MarketHistory;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/** Historique des ventes et achats de l'hotel des ventes. */
public final class AuctionHistoryGui extends PaginatedGui<MarketHistory> {

    public AuctionHistoryGui(NTHCore plugin, Player player) {
        super(plugin, player);
        setEntries(plugin.marketDao().ahHistory(player.getUniqueId(), 200));
    }

    @Override
    public String title() {
        return "&8» &6&lHistorique des ventes";
    }

    @Override
    protected String emptyLabel() {
        return "Aucune vente enregistree.";
    }

    @Override
    protected ItemStack entryItem(MarketHistory entry) {
        Material material = Material.matchMaterial(entry.material() == null ? "" : entry.material());
        return Items.of(material == null ? Material.PAPER : material,
                "&f" + Text.niceMaterial(entry.material() == null ? "objet" : entry.material()),
                List.of(
                        "&8Transaction #" + entry.id(),
                        "",
                        "&7Prix : &6" + Text.money(entry.total()),
                        "&7Acheteur : &b" + (entry.other() == null ? "-" : entry.other()),
                        "&7Date : &8" + Text.date(entry.created())));
    }

    @Override
    protected void renderFooter() {
        set(47, Items.button(Material.GOLD_INGOT, "&6&lHotel des ventes",
                        List.of("&7Retourner aux annonces.")),
                event -> player.performCommand("ah"));
        backToMenu(46);
    }
}
