package com.nthcore.bedwars;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Items;
import com.nthcore.core.Text;
import com.nthcore.gui.Gui;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Menu des améliorations d'équipe et des pièges BedWars. */
public final class UpgradeGui extends Gui {

    private static final int[] UPGRADE_SLOTS = {11, 12, 13, 14, 15, 16};
    private static final int[] TRAP_SLOTS = {29, 30, 31, 32};

    private final BedWarsGame game;

    public UpgradeGui(NTHCore plugin, Player player, BedWarsGame game) {
        super(plugin, player);
        this.game = game;
    }

    @Override
    public String title() {
        return "&8» &b&lAméliorations d'équipe";
    }

    @Override
    public int rows() {
        return 5;
    }

    @Override
    public void render() {
        frame();
        TeamUpgrades upgrades = game.upgradesFor(player);
        TeamColor team = game.teamOf(player);
        set(4, Items.glowButton(Material.NETHER_STAR, "&b&lAméliorations",
                List.of("&7Équipe : " + (team == null ? "&7aucune" : team.colored()),
                        "&7Les améliorations profitent à toute l'équipe.",
                        "",
                        "&7Fer : &f" + Items.count(player, Material.IRON_INGOT),
                        "&7Or : &6" + Items.count(player, Material.GOLD_INGOT),
                        "&7Diamants : &b" + Items.count(player, Material.DIAMOND),
                        "&7Émeraudes : &a" + Items.count(player, Material.EMERALD))));

        for (int i = 0; i < TeamUpgrade.values().length && i < UPGRADE_SLOTS.length; i++) {
            TeamUpgrade upgrade = TeamUpgrade.values()[i];
            int level = upgrades == null ? 0 : upgrades.level(upgrade);
            boolean max = level >= upgrade.maxLevel();
            List<String> lore = new ArrayList<>();
            lore.add("&8▬▬▬▬▬▬▬▬▬▬▬▬");
            lore.add("&7" + upgrade.description());
            lore.add("&7Niveau : &e" + level + "&7/&e" + upgrade.maxLevel());
            if (max) {
                lore.add("&aNiveau maximum atteint.");
            } else {
                lore.add("&7Prix : &e" + upgrade.cost(level) + " "
                        + Text.niceMaterial(upgrade.currency().name()));
                lore.add("&7Tu as : &f" + Items.count(player, upgrade.currency()));
                lore.add("&eClic pour améliorer");
            }
            lore.add("&8▬▬▬▬▬▬▬▬▬▬▬▬");
            set(UPGRADE_SLOTS[i], Items.of(upgrade.icon(),
                            (max ? "&a&l" : "&b&l") + upgrade.label(), lore),
                    event -> {
                        Fx.click(player);
                        game.buyUpgrade(player, upgrade);
                        refresh();
                    });
        }

        set(22, Items.of(Material.REDSTONE_TORCH, "&c&lPièges de base", List.of(
                "&7Un piège se consomme quand un ennemi",
                "&7entre dans le rayon de votre base.",
                "&7Achète-en plusieurs pour les enchaîner.")), null);

        for (int i = 0; i < TrapType.values().length && i < TRAP_SLOTS.length; i++) {
            TrapType trap = TrapType.values()[i];
            boolean owned = upgrades != null && upgrades.hasTrap(trap);
            List<String> lore = List.of(
                    "&8▬▬▬▬▬▬▬▬▬▬▬▬",
                    "&7" + trap.description(),
                    "&7Prix : &e" + trap.cost() + " " + Text.niceMaterial(trap.currency().name()),
                    "&7Tu as : &f" + Items.count(player, trap.currency()),
                    owned ? "&aDéjà installé" : "&eClic pour installer",
                    "&8▬▬▬▬▬▬▬▬▬▬▬▬");
            set(TRAP_SLOTS[i], Items.of(trap.icon(),
                            (owned ? "&a&l" : "&c&l") + trap.label(), lore),
                    event -> {
                        Fx.click(player);
                        game.buyTrap(player, trap);
                        refresh();
                    });
        }

        closeButton(40);
    }
}
