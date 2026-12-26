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
        return 4;
    }

    @Override
    public void render() {
        frame();
        TeamUpgrades upgrades = game.upgradesFor(player);
        TeamColor team = game.teamOf(player);
        set(4, Items.glowButton(Material.NETHER_STAR, "&b&lAméliorations",
                List.of("&7Équipe : " + (team == null ? "&7aucune" : team.colored()),
                        "&7Fer : &f" + Items.count(player, Material.IRON_INGOT)
                                + " &8• &6Or : &6" + Items.count(player, Material.GOLD_INGOT),
                        "&bDiamants : &b" + Items.count(player, Material.DIAMOND)
                                + " &8• &aÉmeraudes : &a" + Items.count(player, Material.EMERALD))));

        TeamUpgrade[] upgradeValues = TeamUpgrade.values();
        int upgradeCount = Math.min(upgradeValues.length, 7);
        int[] upgradeSlots = centeredSlots(1, upgradeCount);
        for (int i = 0; i < upgradeCount; i++) {
            TeamUpgrade upgrade = upgradeValues[i];
            int level = upgrades == null ? 0 : upgrades.level(upgrade);
            boolean max = level >= upgrade.maxLevel();
            List<String> lore = new ArrayList<>();
            lore.add("&7" + upgrade.description());
            lore.add("&7Niveau : &e" + level + "&7/&e" + upgrade.maxLevel());
            if (max) {
                lore.add("&aNiveau maximum");
            } else {
                lore.add("&7Prix : &e" + upgrade.cost(level) + " "
                        + Text.niceMaterial(upgrade.currency().name()));
                lore.add("&7Tu as : &f" + Items.count(player, upgrade.currency()));
            }
            set(upgradeSlots[i], Items.of(upgrade.icon(),
                            (max ? "&a&l" : "&b&l") + upgrade.label(), lore),
                    event -> {
                        Fx.click(player);
                        game.buyUpgrade(player, upgrade);
                        refresh();
                    });
        }

        TrapType[] traps = TrapType.values();
        int trapCount = Math.min(traps.length, 7);
        int[] trapSlots = centeredSlots(2, trapCount);
        for (int i = 0; i < trapCount; i++) {
            TrapType trap = traps[i];
            boolean owned = upgrades != null && upgrades.hasTrap(trap);
            List<String> lore = new ArrayList<>();
            lore.add("&7" + trap.description());
            lore.add("&7Prix : &e" + trap.cost() + " " + Text.niceMaterial(trap.currency().name()));
            lore.add("&7Tu as : &f" + Items.count(player, trap.currency()));
            if (owned) {
                lore.add("&aDéjà installé");
            }
            set(trapSlots[i], Items.of(trap.icon(),
                            (owned ? "&a&l" : "&c&l") + trap.label(), lore),
                    event -> {
                        Fx.click(player);
                        game.buyTrap(player, trap);
                        refresh();
                    });
        }

        int[] footer = centeredSlots(3, 2);
        set(footer[0], Items.of(Material.REDSTONE_TORCH, "&c&lPièges de base",
                List.of("&7Un piège se consomme quand un ennemi entre dans la base.")));
        closeButton(footer[1]);
    }
}
