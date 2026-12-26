package com.churos.economy.gui;

import com.churos.ChurosSMP;
import com.churos.core.Fx;
import com.churos.core.Items;
import com.churos.core.Text;
import com.churos.gui.Gui;
import com.churos.model.Account;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;

/** Banque : depot, retrait, historique. */
public final class BankGui extends Gui {

    public BankGui(ChurosSMP plugin, Player player) {
        super(plugin, player);
    }

    @Override
    public String title() {
        return "&8» &6&lBanque CHUROS";
    }

    @Override
    public int rows() {
        return 4;
    }

    @Override
    public void render() {
        frame();
        Account account = plugin.accounts().get(player.getUniqueId());

        int[] info = centeredSlots(1, 3);
        boolean interest = plugin.cfg().economy().bool("bank.interest.enabled", true);
        double percent = plugin.cfg().economy().dec("bank.interest.percent", 2D);
        int hours = Math.max(1, plugin.cfg().economy().integer("bank.interest.interval-hours", 24));
        set(info[0], Items.of(Material.GOLD_NUGGET, "&e&lEspeces", List.of(
                "&7Disponible : &a" + Text.money(account.balance),
                "&8Non protege")));
        set(info[1], Items.glowButton(Material.GOLD_BLOCK, "&6&lBanque", List.of(
                "&7Depose : &6" + Text.money(account.bank),
                interest ? "&7Interets : &a" + percent + "% / " + hours + "h" : "&7Interets : &cdesactives")));
        set(info[2], Items.of(Material.DIAMOND, "&b&lPatrimoine", List.of(
                "&7Total : &e" + Text.money(account.balance + account.bank))));

        int[] actions = centeredSlots(2, 3);
        set(actions[0], Items.button(Material.CHEST, "&a&lDeposer", List.of("&7Vers la banque.")),
                event -> askAmount(true));
        set(actions[1], Items.button(Material.BOOK, "&b&lHistorique", List.of("&7Dernieres operations.")),
                event -> new BankHistoryGui(plugin, player).open());
        set(actions[2], Items.button(Material.HOPPER, "&c&lRetirer", List.of("&7Depuis la banque.")),
                event -> askAmount(false));

        long max = plugin.cfg().economy().money("bank.interest.max", "50000");
        long last;
        try {
            last = Long.parseLong(plugin.prefs().get(player.getUniqueId(), "bank.interest.last", "0"));
        } catch (NumberFormatException e) {
            last = 0L;
        }
        long intervalMs = hours * 3_600_000L;
        long next = last <= 0 ? 0L : Math.max(0L, last + intervalMs - System.currentTimeMillis());
        List<String> investLore = new java.util.ArrayList<>();
        if (interest) {
            investLore.add("&7Taux : &a" + percent + "% &7/ &f" + hours + "h &8• &7Plafond : &e" + Text.money(max));
            investLore.add(next <= 0 ? "&7Prochain versement : &aimmediat"
                    : "&7Prochain versement : &f" + Text.duration(next));
        } else {
            investLore.add("&cInvestissements desactives");
        }

        int[] footer = centeredSlots(3, 3);
        set(footer[0], Items.of(Material.EMERALD, "&a&lInvestissements", investLore));
        set(footer[1], Items.button(Material.GOLD_INGOT, "&e&lClassement", List.of("&7Joueurs les plus riches.")),
                event -> new BaltopGui(plugin, player).open());
        closeButton(footer[2]);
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
