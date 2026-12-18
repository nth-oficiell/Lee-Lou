package com.nthcore.kits;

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

/** Aperçu du contenu d'un kit avant récupération. */
public final class KitPreviewGui extends Gui {

    private final KitService service;
    private final KitDef kit;

    public KitPreviewGui(NTHCore plugin, KitService service, Player player, KitDef kit) {
        super(plugin, player);
        this.service = service;
        this.kit = kit;
    }

    @Override
    public String title() {
        return "&8» &b&lKit &8• &f" + Text.plain(kit.name());
    }

    @Override
    public int rows() {
        return 6;
    }

    @Override
    public void render() {
        frame();
        List<Integer> slots = List.of(10, 11, 12, 13, 14, 15, 16,
                19, 20, 21, 22, 23, 24, 25,
                28, 29, 30, 31, 32, 33, 34);
        int index = 0;
        for (ItemStack item : kit.items()) {
            if (index >= slots.size()) {
                break;
            }
            set(slots.get(index), item.clone(), event -> {
            });
            index++;
        }
        boolean unlocked = service.unlocked(player, kit);
        long cooldown = service.cooldownLeft(player, kit);
        int remaining = service.remainingDaily(player);
        List<String> lore = new ArrayList<>();
        lore.add("&7Contenu du kit &f" + Text.plain(kit.name()));
        lore.add("");
        lore.add("&7Cooldown : &f" + Text.duration(kit.cooldownMillis()));
        lore.add("&7Kits restants aujourd'hui : &f" + (remaining < 0 ? "illimite" : remaining));
        if (!unlocked) {
            lore.add("&cTu n'as pas la permission.");
        } else if (cooldown > 0) {
            lore.add("&eDisponible dans &f" + Text.duration(cooldown));
        } else if (remaining == 0) {
            lore.add("&cLimite quotidienne atteinte.");
        } else {
            lore.add("&aDisponible maintenant");
        }
        set(40, Items.glowButton(unlocked && cooldown == 0 && remaining != 0 ? Material.LIME_CONCRETE : Material.GRAY_CONCRETE,
                "&a&lRécupérer le kit", lore), event -> {
            Fx.click(player);
            if (service.claim(player, kit)) {
                player.closeInventory();
            }
        });
        set(44, Items.button(Material.ARMOR_STAND, "&e&lApercu sur un mannequin",
                        List.of("&7Affiche le kit porte sur un mannequin",
                                "&7devant toi pendant quelques secondes.", "", "&eClic pour afficher")),
                event -> {
                    Fx.click(player);
                    if (!service.showMannequin(player, kit)) {
                        plugin.msg().send(player, "kits.mannequin-failed");
                        Fx.error(player);
                    }
                });
        if (player.hasPermission("nthcore.kit.admin")) {
            set(42, Items.button(Material.WRITABLE_BOOK, "&b&lEditer le kit",
                            List.of("&7Modifier le nom, l'icone, les objets,",
                                    "&7le cooldown, le role et la permission.",
                                    "&7Prends le kit sur toi puis applique",
                                    "&7ton inventaire pour changer son contenu.", "", "&eClic pour editer")),
                    event -> {
                        Fx.click(player);
                        new KitEditGui(plugin, service, player, kit).open();
                    });
        }
        backButton(45, () -> new KitGui(plugin, service, player));
        closeButton(49);
    }
}
