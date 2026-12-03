package com.nthcore.homes.gui;

import com.nthcore.NTHCore;
import com.nthcore.core.Items;
import com.nthcore.core.Text;
import com.nthcore.gui.PaginatedGui;
import com.nthcore.homes.HomesModule;
import com.nthcore.model.Home;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/** Liste des homes du joueur. */
public final class HomesGui extends PaginatedGui<Home> {

    private final HomesModule module;

    public HomesGui(NTHCore plugin, Player player, HomesModule module) {
        super(plugin, player);
        this.module = module;
        setEntries(module.homes().homes(player.getUniqueId()));
    }

    @Override
    public String title() {
        int count = entries().size();
        int limit = module.homes().limit(player);
        return "&8» &b&lHomes &8• &f" + count + "&7/&f" + (limit < 0 ? "∞" : limit);
    }

    @Override
    protected ItemStack entryItem(Home home) {
        return Items.of(home.iconMaterial(), "&b&l" + home.name(), List.of(
                "&8Home personnel",
                "",
                "&7Monde : &f" + home.world(),
                "&7Coordonnees : &f" + home.prettyCoords(),
                "",
                "&eClic pour gerer ce home"));
    }

    @Override
    protected void onEntryClick(Home entry) {
        new HomeDetailGui(plugin, player, entry, module).open();
    }

    @Override
    protected String emptyLabel() {
        return "&7Aucun home. Utilise &f/sethome <nom>&7.";
    }

    @Override
    protected void renderFooter() {
        int limit = module.homes().limit(player);
        set(46, Items.button(Material.EMERALD, "&a&lNouveau home", List.of(
                "&7Cree un home a ta position.",
                "&7Commande : &f/sethome <nom>",
                "",
                "&7Limite : &f" + (limit < 0 ? "illimitee" : String.valueOf(limit)))));
        set(50, Items.button(Material.PAPER, "&7&lInformations", List.of(
                "&7Les homes sont sauvegardes en base.",
                "&7Tu peux en creer selon ton grade.")));
        backButton(47, null);
    }
}
