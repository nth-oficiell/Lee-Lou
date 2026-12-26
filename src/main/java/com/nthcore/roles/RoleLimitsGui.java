package com.nthcore.roles;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Items;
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
        return 3;
    }

    @Override
    public void render() {
        frame();
        set(4, Items.of(Material.EMERALD, "&a&lLimites &f" + roleId,
                List.of("&7Tape un nombre, &f-1 &7illimite ou &fdefaut&7.")));
        int[] slots = centeredSlots(1, 3);
        limitButton(slots[0], Material.RED_BED, "Homes", "homes",
                "Homes maximum.");
        limitButton(slots[1], Material.CHEST, "Kits par jour", "kits",
                "Kits maximum par jour.");
        limitButton(slots[2], Material.GOLD_INGOT, "Annonces AH", "ah",
                "Annonces AH actives maximum.");
        int[] footer = centeredSlots(2, 2);
        backButton(footer[0], () -> new RolesGui.EditGui(plugin, module, player, roleId));
        closeButton(footer[1]);
    }

    private void limitButton(int slot, Material material, String label, String type, String description) {
        int current = module.limit(roleId, type);
        String shown = current == RolesModule.UNSET ? "defaut" : current < 0 ? "illimite" : String.valueOf(current);
        set(slot, Items.button(material, "&e&l" + label,
                        List.of("&7" + description,
                                "&7Limite : &f" + shown)),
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
