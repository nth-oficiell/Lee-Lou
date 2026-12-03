package com.nthcore.economy.gui;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Items;
import com.nthcore.core.Text;
import com.nthcore.gui.Gui;
import com.nthcore.model.Account;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;

/** Banque : depot, retrait, historique. */
public final class BankGui extends Gui {

    public BankGui(NTHCore plugin, Player player) {
        super(plugin, player);
    }

    @Override
    public String title() {
        return "&8» &6&lBanque NTH";
    }

    @Override
    public int rows() {
        return 5;
    }

    @Override
    public void render() {
        frame();
        Account account = plugin.accounts().get(player.getUniqueId());

        set(11, Items.of(Material.GOLD_NUGGET, "&e&lEspeces", List.of(
                "&7Argent disponible : &a" + Text.money(account.balance),
                "&8Non protege")));
        set(13, Items.glowButton(Material.GOLD_BLOCK, "&6&lBanque", List.of(
                "&7Argent depose : &6" + Text.money(account.bank),
                "&8Protege et disponible partout")));
        set(15, Items.of(Material.DIAMOND, "&b&lPatrimoine total", List.of(
                "&7Especes + banque :",
                "&e" + Text.money(account.balance + account.bank))));

        set(20, Items.button(Material.CHEST, "&a&lDeposer", List.of(
                        "&7Transferer de l'argent vers la banque.",
                        "",
                        "&eClic pour saisir un montant")),
                event -> askAmount(true));
        set(22, Items.button(Material.BOOK, "&b&lHistorique", List.of(
                        "&7Consulter les dernieres operations.",
                        "",
                        "&eClic pour ouvrir")),
                event -> new BankHistoryGui(plugin, player).open());
        set(24, Items.button(Material.HOPPER, "&c&lRetirer", List.of(
                        "&7Recuperer de l'argent de la banque.",
                        "",
                        "&eClic pour saisir un montant")),
                event -> askAmount(false));

        set(36, Items.button(Material.GOLD_INGOT, "&e&lClassement", List.of("&7Voir les plus riches.")),
                event -> new BaltopGui(plugin, player).open());
        closeButton(40);
    }

    private void askAmount(boolean deposit) {
        Fx.click(player);
        boolean instant = plugin.cfg().economy().bool("bank.use-chat-input", true);
        if (!instant) {
            return;
        }
        plugin.input().askMoney(player, deposit ? "Montant a deposer ?" : "Montant a retirer ?", cents -> {
            boolean success = deposit ? plugin.economy().bankDeposit(player.getUniqueId(), cents)
                    : plugin.economy().bankWithdraw(player.getUniqueId(), cents);
            if (success) {
                Fx.money(player);
                plugin.msg().send(player, deposit ? "economy.bank.deposited" : "economy.bank.withdrawn",
                        "amount", Text.money(cents), "balance", Text.money(plugin.economy().bank(player.getUniqueId())));
            } else {
                Fx.error(player);
                plugin.msg().send(player, "economy.bank.insufficient");
            }
            open();
        }, input -> {
            Fx.error(player);
            plugin.msg().send(player, "economy.invalid-amount");
        });
    }
}
