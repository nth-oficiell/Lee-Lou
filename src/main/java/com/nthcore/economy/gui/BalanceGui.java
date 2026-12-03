package com.nthcore.economy.gui;

import com.nthcore.NTHCore;
import com.nthcore.core.Items;
import com.nthcore.core.Text;
import com.nthcore.gui.Gui;
import com.nthcore.model.Account;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.UUID;

/** Solde du joueur dans une interface premium. */
public final class BalanceGui extends Gui {

    private final UUID target;
    private final String targetName;

    public BalanceGui(NTHCore plugin, Player player, UUID target, String targetName) {
        super(plugin, player);
        this.target = target;
        this.targetName = targetName;
    }

    @Override
    public String title() {
        return "&8» &b&lSolde &8• &f" + targetName;
    }

    @Override
    public int rows() {
        return 3;
    }

    @Override
    public void render() {
        frame();
        Account account = plugin.accounts().get(target);
        set(13, Items.head(target, "&b&l" + targetName, List.of(
                "&8Solde du joueur",
                "",
                "&7Especes : &a" + Text.money(account.balance),
                "&7Banque : &6" + Text.money(account.bank),
                "&7Total : &e" + Text.money(account.balance + account.bank),
                "",
                "&7Niveau : &b" + account.level)));
        if (target.equals(player.getUniqueId())) {
            set(11, Items.button(Material.ENDER_CHEST, "&6&lBanque",
                            List.of("&7Deposer ou retirer de l'argent.", "", "&eClic pour ouvrir")),
                    event -> new BankGui(plugin, player).open());
        }
        set(15, Items.button(Material.GOLD_INGOT, "&e&lClassement",
                        List.of("&7Voir les joueurs les plus riches.", "", "&eClic pour ouvrir")),
                event -> new BaltopGui(plugin, player).open());
        closeButton(22);
    }
}
