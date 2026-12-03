package com.nthcore.auction.gui;

import com.nthcore.NTHCore;
import com.nthcore.auction.AuctionModule;
import com.nthcore.core.Fx;
import com.nthcore.core.Items;
import com.nthcore.core.Text;
import com.nthcore.gui.PaginatedGui;
import com.nthcore.model.Listing;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

/** Annonces du joueur : annulation et recuperation des objets expires. */
public final class OwnListingsGui extends PaginatedGui<Listing> {

    private final AuctionModule module;

    public OwnListingsGui(NTHCore plugin, Player player, AuctionModule module) {
        super(plugin, player);
        this.module = module;
        reloadEntries();
    }

    public void reloadEntries() {
        setEntries(module.ownListings(player));
    }

    @Override
    public String title() {
        return "&8» &b&lMes ventes";
    }

    @Override
    protected String emptyLabel() {
        return "Tu n'as aucune annonce en cours.";
    }

    @Override
    protected ItemStack entryItem(Listing listing) {
        ItemStack base = module.itemOf(listing);
        if (base == null) {
            return Items.of(Material.BARRIER, "&cAnnonce illisible",
                    List.of("&7Signale cette annonce au staff.", "&8#" + listing.id()));
        }
        ItemStack display = base.clone();
        ItemMeta meta = display.getItemMeta();
        if (meta != null) {
            List<String> lore = meta.hasLore() && meta.getLore() != null
                    ? new ArrayList<>(meta.getLore()) : new ArrayList<>();
            lore.add("");
            lore.add("&8Annonce #" + listing.id());
            lore.add("&7Prix : &6" + Text.money(listing.price()));
            if (listing.expired()) {
                lore.add("&cExpiree");
                lore.add("");
                lore.add("&eClic : &7récupérer l'objet");
            } else {
                lore.add("&7Expire dans : &f" + listing.remainingLabel());
                lore.add("");
                lore.add("&cClic : annuler et récupérer l'objet");
            }
            meta.setLore(Text.color(lore));
            display.setItemMeta(meta);
        }
        return display;
    }

    @Override
    protected void onEntryClick(Listing listing) {
        boolean ok = listing.expired() ? module.collect(player, listing.id()) : module.cancel(player, listing.id());
        if (ok) {
            Fx.success(player);
            reloadEntries();
            refresh();
        } else {
            reloadEntries();
            refresh();
        }
    }

    @Override
    protected void renderFooter() {
        set(47, Items.button(Material.GOLD_INGOT, "&6&lHotel des ventes",
                        List.of("&7Retourner aux annonces.", "", "&eClic pour ouvrir")),
                event -> {
                    Fx.click(player);
                    module.open(player);
                });
        set(51, Items.button(Material.MAP, "&6&lHistorique",
                        List.of("&7Tes ventes et achats recents.", "", "&eClic pour ouvrir")),
                event -> {
                    Fx.click(player);
                    module.openHistory(player);
                });
        backToMenu(46);
    }
}
