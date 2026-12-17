package com.nthcore.roles;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Items;
import com.nthcore.core.Text;
import com.nthcore.gui.Gui;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;

/** Limites par role : homes, kits par jour et annonces AH. */
public final class RoleLimitsGui extends Gui {

    private final RolesModule module;
    private final String roleId;

    public RoleLimitsGui(NTHCore plugin, RolesModule module, Player player, String roleId) {
        super(plugin, player);
        this.module = module;
        this.roleId = roleId;
    }

    @Override
    public String title() {
        return "&8» &a&lLimites &8• &f" + roleId;
    }

    @Override
    public int rows() {
        return 4;
    }

    @Override
    public void render() {
        frame();
        set(4, Items.of(Material.EMERALD, "&a&lLimites du role &f" + roleId,
                List.of("&7Tape un nombre, &f-1 &7pour illimite,",
                        "&7ou &fdefaut &7pour retirer la limite.")));
        limitButton(11, Material.RED_BED, "Homes", "homes",
                "Nombre maximum de homes.");
        limitButton(13, Material.CHEST, "Kits par jour", "kits",
                "Nombre maximum de kits recuperes par jour.");
        limitButton(15, Material.GOLD_INGOT, "Annonces AH", "ah",
                "Nombre maximum d'annonces actives a l'hotel des ventes.");
        backButton(30, () -> new RolesGui.EditGui(plugin, module, player, roleId));
        closeButton(32);
    }

    private void limitButton(int slot, Material material, String label, String type, String description) {
        int current = module.limit(roleId, type);
        String shown = current == RolesModule.UNSET ? "defaut" : current < 0 ? "illimite" : String.valueOf(current);
        set(slot, Items.button(material, "&e&l" + label,
                        List.of("&7" + description,
                                "",
                                "&7Limite actuelle : &f" + shown,
                                "",
                                "&eClic pour modifier")),
                event -> {
                    Fx.click(player);
                    plugin.input().ask(player, "Limite " + label + " pour " + roleId
                            + " ? (nombre, -1 illimite, defaut)", input -> {
                        String clean = input.trim().toLowerCase(java.util.Locale.ROOT);
                        Integer value;
                        if (clean.equals("defaut") || clean.equals("default") || clean.equals("aucun")) {
                            value = null;
                        } else if (clean.equals("-1") || clean.equals("illimite") || clean.equals("unlimited")) {
                            value = -1;
                        } else {
                            try {
                                value = Math.max(-1, Integer.parseInt(clean));
                            } catch (NumberFormatException e) {
                                plugin.msg().send(player, "general.invalid-number");
                                return;
                            }
                        }
                        module.setLimit(roleId, type, value);
                        String text = value == null ? "defaut" : value < 0 ? "illimite" : String.valueOf(value);
                        plugin.msg().send(player, "roles.limit-set",
                                "role", roleId, "limit", label, "value", text);
                        new RoleLimitsGui(plugin, module, player, roleId).open();
                    });
                });
    }
}
