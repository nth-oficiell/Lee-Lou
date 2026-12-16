package com.nthcore.anticheat;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Items;
import com.nthcore.gui.Gui;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Fiche staff /sus : profil, mesures et violations Matrix. */
public final class SusGui extends Gui {

    private static final int[] CHECK_SLOTS = {
            9, 10, 11, 12, 13, 14, 15, 16, 17,
            18, 19, 20, 21, 22, 23, 24, 25, 26};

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
        return 5;
    }

    @Override
    public void render() {
        frame();
        set(4, Items.head(target.getUniqueId(), "&c&l" + target.getName(), List.of(
                "&7Ping : &f" + target.getPing() + " ms",
                "&7Violations : &c" + data.totalViolations(),
                "&7CPS : &f" + data.cps(),
                "&7Portee moyenne : &f" + String.format(Locale.ROOT, "%.2f", data.averageReach()) + " &7blocs",
                "",
                "&7Kills : &f" + data.kills() + " &8• &7Morts : &f" + data.deaths(),
                "&7Totems : &f" + data.totems() + " &8• &7Portee : &f" + data.reachSamples() + " coups")));

        for (int i = 0; i < CheckType.values().length && i < CHECK_SLOTS.length; i++) {
            CheckType type = CheckType.values()[i];
            int count = data.count(type);
            List<String> lore = new ArrayList<>();
            lore.add("&7Violations : &c" + count);
            String info = data.lastInfo(type);
            if (!info.isEmpty()) {
                lore.add("&7Dernier constat : &f" + info);
            }
            set(CHECK_SLOTS[i], Items.of(count > 0 ? Material.RED_DYE : Material.GRAY_DYE,
                    (count > 0 ? "&c&l" : "&7&l") + type.display(), lore), null);
        }

        set(38, Items.button(Material.ENDER_PEARL, "&d&lSe teleporter",
                        List.of("&7Rejoindre &f" + target.getName())),
                event -> {
                    Fx.click(player);
                    player.closeInventory();
                    player.teleport(target.getLocation());
                    plugin.msg().sendRaw(player, plugin.msg().prefix() + "&aTeleporte a &f" + target.getName() + "&a.");
                });
        set(40, Items.button(Material.COMPASS, "&b&lRafraichir", List.of("&7Actualiser les mesures.")),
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
        set(42, Items.button(Material.BARRIER, "&c&lFermer", List.of("&7Fermer la fiche.")),
                event -> {
                    Fx.click(player);
                    player.closeInventory();
                });
    }

}
