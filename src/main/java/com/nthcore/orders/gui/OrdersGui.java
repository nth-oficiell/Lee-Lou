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

/** Liste paginee des commandes d'achat ouvertes. */
public final class OrdersGui extends PaginatedGui<MarketOrder> {

    private final OrdersModule module;
    private final String filter;

    public OrdersGui(NTHCore plugin, Player player, OrdersModule module, String filter) {
        super(plugin, player);
        this.module = module;
        this.filter = filter;
        reloadEntries();
    }

    public void reloadEntries() {
        setEntries(filter == null || filter.isBlank() ? module.browse() : module.search(filter));
    }

    @Override
    public String title() {
        return "&8» &d&lCommandes d'achat";
    }

    @Override
    protected String emptyLabel() {
        return "Aucune commande ouverte pour le moment.";
    }

    @Override
    protected ItemStack entryItem(MarketOrder order) {
        List<String> lore = new java.util.ArrayList<>();
        lore.add("&8Commande #" + order.id());
        lore.add("");
        lore.add("&7Objet : &f" + Text.niceMaterial(order.material().name()));
        lore.add("&7Restant : &e" + order.remaining() + "&7/&f" + order.amount());
        lore.add("&7Prix unitaire : &6" + Text.money(order.unitPrice()));
        lore.add("&7Valeur restante : &a" + Text.money(order.totalValue()));
        lore.add("&7Demandeur : &b" + order.ownerName());
        lore.add("&7Date : &8" + Text.date(order.created()));
        lore.add("");
        lore.add("&eClic : &7vendre tes objets a ce prix");
        return Items.of(order.material(),
                "&d" + Text.niceMaterial(order.material().name()) + " &8x" + order.remaining(),
                lore, 1, order.unitPrice() > 0);
    }

    @Override
    protected void onEntryClick(MarketOrder order) {
        int filled = module.fillFromInventory(player, order.id());
        if (filled > 0) {
            reloadEntries();
            refresh();
        }
    }

    @Override
    protected void renderFooter() {
        set(47, Items.button(Material.CHEST, "&b&lMes commandes",
                        List.of("&7Voir et annuler tes commandes.", "", "&eClic pour ouvrir")),
                event -> {
                    Fx.click(player);
                    module.openOwn(player);
                });
        set(50, Items.button(Material.EMERALD, "&a&lCreer une commande",
                        List.of("&7Réserve de l'argent et indique", "&7l'objet que tu recherches.", "",
                                "&eClic pour creer")),
                event -> {
                    Fx.click(player);
                    player.closeInventory();
                    player.performCommand("orders creer");
                });
        set(51, Items.button(Material.COMPASS, "&e&lRechercher",
                        List.of("&7Filtrer les commandes par objet.", "", "&eClic pour saisir un nom")),
                event -> {
                    Fx.click(player);
                    plugin.input().ask(player, "Quel objet rechercher ?", input ->
                            new OrdersGui(plugin, player, module, input).open());
                });
        set(52, Items.button(Material.MAP, "&6&lHistorique",
                        List.of("&7Tes dernieres transactions.", "", "&eClic pour ouvrir")),
                event -> {
                    Fx.click(player);
                    module.openHistory(player);
                });
        backToMenu(46);
    }
}
