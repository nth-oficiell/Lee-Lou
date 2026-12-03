package com.nthcore.anticheat;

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
import java.util.Locale;

/** Fiche staff /sus : profil, combat, totems et violations. */
public final class SusGui extends Gui {

    private static final int[] VIOLATION_SLOTS = {10, 11, 12, 13, 14, 15, 16, 19, 21};

    private final AntiCheatModule module;
    private final Player target;
    private final PlayerData data;

    public SusGui(NTHCore plugin, AntiCheatModule module, Player viewer, Player target, PlayerData data) {
        super(plugin, viewer);
        this.module = module;
        this.target = target;
        this.data = data;
    }

    @Override
    public String title() {
        return plugin.msg().text("sus.title", "player", target.getName());
    }

    @Override
    public int rows() {
        return 6;
    }

    @Override
    public void render() {
        frame();
        set(4, Items.head(target.getUniqueId(), "&c&l" + target.getName(), List.of(
                "&8▬▬▬▬▬▬▬▬▬▬▬▬▬▬",
                "&7Ping : &f" + target.getPing() + " ms",
                "&7Mode : &f" + target.getGameMode().name(),
                "&7Vie : &c" + Math.round(target.getHealth()) + "&7/&c" + Math.round(maxHealth()),
                "&7Faim : &e" + target.getFoodLevel() + "&7/&e20",
                "&8▬▬▬▬▬▬▬▬▬▬▬▬▬▬",
                "&7Violations : &c" + data.totalViolations(),
                "&7CPS : &f" + data.cps(),
                "&7Portee moyenne : &f" + String.format(Locale.ROOT, "%.2f", data.averageReach()) + " &7blocs")));

        set(19, stat(Material.TOTEM_OF_UNDYING, "&6&lTotems pop", data.totems(),
                "&7Totems consommes pendant les combats."));
        set(23, stat(Material.GRASS_BLOCK, "&a&lBlocs poses", data.placedCount(),
                "&7Total depuis la connexion."));
        set(25, stat(Material.IRON_PICKAXE, "&b&lBlocs casses", data.brokenCount(),
                "&7Total depuis la connexion."));
        set(29, stat(Material.IRON_SWORD, "&c&lKills", data.kills(), "&7Kills suivis par l'anti-triche."));
        set(31, stat(Material.SKELETON_SKULL, "&7&lMorts", data.deaths(), "&7Morts suivies."));
        set(33, stat(Material.ENDER_EYE, "&d&lPortee", data.reachSamples(),
                "&7Echantillons de portee : &f" + data.reachSamples()));

        for (int i = 0; i < CheckType.values().length && i < VIOLATION_SLOTS.length; i++) {
            CheckType type = CheckType.values()[i];
            int count = data.count(type);
            List<String> lore = new ArrayList<>();
            lore.add("&8▬▬▬▬▬▬▬▬▬▬▬▬");
            lore.add("&7Violations : &c" + count);
            String info = data.lastInfo(type);
            if (!info.isEmpty()) {
                lore.add("&7Dernier constat : &f" + info);
            }
            lore.add("&8▬▬▬▬▬▬▬▬▬▬▬▬");
            Material material = count > 0 ? Material.RED_DYE : Material.GRAY_DYE;
            set(VIOLATION_SLOTS[i], Items.of(material, (count > 0 ? "&c&l" : "&7&l") + type.display(),
                    lore), null);
        }

        set(45, Items.button(Material.ENDER_PEARL, "&d&lSe teleporter",
                        List.of("&7Rejoindre &f" + target.getName() + "&7.", "", "&eClic pour y aller.")),
                event -> {
                    Fx.click(player);
                    player.closeInventory();
                    player.teleport(target.getLocation());
                    plugin.msg().sendRaw(player, plugin.msg().prefix() + "&aTeleporte a &f" + target.getName() + "&a.");
                });
        set(49, Items.button(Material.BARRIER, "&c&lFermer",
                        List.of("&7Fermer la fiche.")),
                event -> {
                    Fx.click(player);
                    player.closeInventory();
                });
        set(53, Items.button(Material.COMPASS, "&b&lRafraichir",
                        List.of("&7Actualiser les mesures.", "", "&eClic pour rafraichir.")),
                event -> {
                    Fx.click(player);
                    PlayerData current = module.data(target);
                    if (current == null) {
                        plugin.msg().send(player, "general.target-offline");
                        player.closeInventory();
                        return;
                    }
                    new SusGui(plugin, module, player, target, current).open();
                });
    }

    private ItemStack stat(Material material, String name, int value, String description) {
        return Items.of(material, name, List.of(
                "&8▬▬▬▬▬▬▬▬▬▬▬▬",
                "&7Valeur : &f" + value,
                "&8▬▬▬▬▬▬▬▬▬▬▬▬",
                description));
    }

    private double maxHealth() {
        var attribute = target.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH);
        return attribute == null ? 20D : attribute.getValue();
    }
}
