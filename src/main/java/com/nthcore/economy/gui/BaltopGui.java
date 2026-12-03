package com.nthcore.economy.gui;

import com.nthcore.NTHCore;
import com.nthcore.core.Text;
import com.nthcore.gui.PaginatedGui;
import com.nthcore.model.Account;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Classement des joueurs les plus riches. */
public final class BaltopGui extends PaginatedGui<Account> {

    public BaltopGui(NTHCore plugin, Player player) {
        super(plugin, player);
        setEntries(plugin.economy().top("balance", 50));
    }

    @Override
    public String title() {
        return "&8» &6&lClassement &8• &eRichesse";
    }

    @Override
    protected ItemStack entryItem(Account account) {
        int rank = entries().indexOf(account) + 1;
        Material material = switch (rank) {
            case 1 -> Material.GOLD_BLOCK;
            case 2 -> Material.IRON_BLOCK;
            case 3 -> Material.COPPER_BLOCK;
            default -> Material.PLAYER_HEAD;
        };
        List<String> lore = new ArrayList<>();
        lore.add("&8Rang #" + rank);
        lore.add("");
        lore.add("&7Especes : &a" + Text.money(account.balance));
        lore.add("&7Banque : &6" + Text.money(account.bank));
        lore.add("&7Total : &e" + Text.money(account.balance + account.bank));
        if (material == Material.PLAYER_HEAD) {
            return com.nthcore.core.Items.head(account.uuid, "&e#" + rank + " &f" + account.name, lore);
        }
        return com.nthcore.core.Items.of(material, "&6#" + rank + " &f" + account.name, lore, 1, rank == 1);
    }
}
