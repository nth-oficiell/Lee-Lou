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

/** Solde du joueur dans une interface compacte. */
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
        boolean self = target.equals(player.getUniqueId());
        int[] content = centeredSlots(1, self ? 3 : 2);
        int index = 0;

        if (self) {
            set(content[index++], Items.button(Material.ENDER_CHEST, "&6&lBanque",
                            List.of("&7Deposer ou retirer.")),
                    event -> new BankGui(plugin, player).open());
        }
        set(content[index++], Items.head(target, "&b&l" + targetName, List.of(
                "&7Especes : &a" + Text.money(account.balance),
                "&7Banque : &6" + Text.money(account.bank),
                "&7Total : &e" + Text.money(account.balance + account.bank),
                "&7Niveau : &b" + account.level)));
        set(content[index], Items.button(Material.GOLD_INGOT, "&e&lClassement",
                        List.of("&7Joueurs les plus riches.")),
                event -> new BaltopGui(plugin, player).open());
        closeButton(22);
    }
}
