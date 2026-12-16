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
        boolean interest = plugin.cfg().economy().bool("bank.interest.enabled", true);
        double percent = plugin.cfg().economy().dec("bank.interest.percent", 2D);
        int hours = Math.max(1, plugin.cfg().economy().integer("bank.interest.interval-hours", 24));
        set(13, Items.glowButton(Material.GOLD_BLOCK, "&6&lBanque", List.of(
                "&7Argent depose : &6" + Text.money(account.bank),
                "&8Protege et disponible partout",
                interest ? "&7Interets : &a" + percent + "% / " + hours + "h" : "&7Interets : &cdesactives")));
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

        long max = plugin.cfg().economy().money("bank.interest.max", "1000000");
        long last;
        try {
            last = Long.parseLong(plugin.prefs().get(player.getUniqueId(), "bank.interest.last", "0"));
        } catch (NumberFormatException e) {
            last = 0L;
        }
        long intervalMs = hours * 3_600_000L;
        long next = last <= 0 ? 0L : Math.max(0L, last + intervalMs - System.currentTimeMillis());
        List<String> investLore = new java.util.ArrayList<>();
        investLore.add("&7Place ton argent en banque pour gagner");
        investLore.add("&7des interets automatiques.");
        investLore.add("");
        investLore.add("&7Taux : &a" + percent + "% &7toutes les &f" + hours + "h");
        investLore.add("&7Plafond : &e" + Text.money(max));
        if (interest) {
            investLore.add(next <= 0 ? "&7Prochain versement : &aimmediat"
                    : "&7Prochain versement : &f" + Text.duration(next));
        } else {
            investLore.add("&cInvestissements desactives");
        }
        set(31, Items.of(Material.EMERALD, "&a&lInvestissements", investLore));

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
