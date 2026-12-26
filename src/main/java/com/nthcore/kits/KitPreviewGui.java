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

/** Aperçu du contenu d'un kit avant récupération : 5 lignes, contenu centre. */
public final class KitPreviewGui extends Gui {

    private static final int PER_ROW = 7;
    private static final int CONTENT_ROWS = 3;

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
        return CONTENT_ROWS + 2;
    }

    @Override
    public void render() {
        frame();
        List<ItemStack> items = kit.items();
        int limit = Math.min(items.size(), CONTENT_ROWS * PER_ROW);
        int index = 0;
        for (int r = 0; r < CONTENT_ROWS && index < limit; r++) {
            int count = Math.min(PER_ROW, limit - index);
            int[] slots = centeredSlots(1 + r, count);
            for (int i = 0; i < count; i++) {
                set(slots[i], items.get(index++).clone());
            }
        }

        boolean unlocked = service.unlocked(player, kit);
        long cooldown = service.cooldownLeft(player, kit);
        int remaining = service.remainingDaily(player);
        List<String> claimLore = new ArrayList<>();
        claimLore.add("&7Cooldown : &f" + Text.duration(kit.cooldownMillis()));
        claimLore.add("&7Kits restants : &f" + (remaining < 0 ? "illimite" : remaining));
        if (!unlocked) {
            claimLore.add("&cTu n'as pas la permission.");
        } else if (cooldown > 0) {
            claimLore.add("&eDisponible dans &f" + Text.duration(cooldown));
        } else if (remaining == 0) {
            claimLore.add("&cLimite quotidienne atteinte.");
        } else {
            claimLore.add("&aDisponible");
        }
        ItemStack claimItem = Items.glowButton(
                unlocked && cooldown == 0 && remaining != 0 ? Material.LIME_CONCRETE : Material.GRAY_CONCRETE,
                "&a&lRécupérer le kit", claimLore);

        boolean admin = player.hasPermission("nthcore.kit.admin");
        int[] footer = centeredSlots(rows() - 1, admin ? 5 : 4);
        int f = 0;
        backButton(footer[f++], () -> new KitGui(plugin, service, player));
        if (admin) {
            set(footer[f++], Items.button(Material.WRITABLE_BOOK, "&b&lEditer le kit",
                            List.of("&7Nom, icone, objets, cooldown, role, permission.",
                                    "&7Prends le kit sur toi puis applique ton inventaire.")),
                    event -> {
                        Fx.click(player);
                        new KitEditGui(plugin, service, player, kit).open();
                    });
        }
        set(footer[f++], Items.button(Material.ARMOR_STAND, "&e&lApercu sur un mannequin",
                        List.of("&7Affiche le kit porte sur un mannequin.")),
                event -> {
                    Fx.click(player);
                    if (!service.showMannequin(player, kit)) {
                        plugin.msg().send(player, "kits.mannequin-failed");
                        Fx.error(player);
                    }
                });
        set(footer[f++], claimItem, event -> {
            Fx.click(player);
            if (service.claim(player, kit)) {
                player.closeInventory();
            }
        });
        closeButton(footer[f++]);
    }
}
