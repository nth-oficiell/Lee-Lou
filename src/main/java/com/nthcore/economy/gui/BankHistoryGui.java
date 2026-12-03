package com.nthcore.economy.gui;

import com.nthcore.NTHCore;
import com.nthcore.core.Items;
import com.nthcore.core.Text;
import com.nthcore.gui.PaginatedGui;
import com.nthcore.model.BankEntry;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/** Historique des operations bancaires. */
public final class BankHistoryGui extends PaginatedGui<BankEntry> {

    public BankHistoryGui(NTHCore plugin, Player player) {
        super(plugin, player);
        setEntries(plugin.economy().history(player.getUniqueId(), 100));
    }

    @Override
    public String title() {
        return "&8» &b&lHistorique bancaire";
    }

    @Override
    protected ItemStack entryItem(BankEntry entry) {
        boolean credit = entry.amount() >= 0;
        return Items.of(credit ? Material.LIME_DYE : Material.RED_DYE,
                (credit ? "&a" : "&c") + entry.type(),
                List.of(
                        "&7Montant : " + (credit ? "&a+" : "&c") + Text.money(entry.amount()),
                        "&7Detail : &f" + (entry.detail() == null || entry.detail().isBlank() ? "-" : entry.detail()),
                        "&7Date : &8" + Text.date(entry.created())));
    }

    @Override
    protected void renderFooter() {
        backButton(45, () -> new BankGui(plugin, player));
    }
}
