package com.nthcore.roles;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Items;
import com.nthcore.gui.PaginatedGui;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Selecteur de permissions : ajoute ou retire une permission a un role sans la taper. */
final class PermissionPickerGui extends PaginatedGui<String> {

    private final RolesModule module;
    private final String roleId;
    private final boolean adding;

    PermissionPickerGui(NTHCore plugin, RolesModule module, Player player, String roleId, boolean adding) {
        super(plugin, player);
        this.module = module;
        this.roleId = roleId;
        this.adding = adding;
        reload();
    }

    private void reload() {
        RolesModule.RoleDef def = module.definition(roleId);
        List<String> current = def == null ? List.of() : def.permissions();
        if (adding) {
            List<String> list = new ArrayList<>();
            for (String perm : PermissionCatalog.all(plugin)) {
                if (!current.contains(perm)) {
                    list.add(perm);
                }
            }
            setEntries(list);
        } else {
            setEntries(PermissionCatalog.forRole(module, roleId));
        }
    }

    @Override
    public String title() {
        return "&8» &b&l" + (adding ? "Ajouter" : "Retirer") + " &8• &f" + roleId;
    }

    @Override
    protected String emptyLabel() {
        return adding
                ? "&7Toutes les permissions connues sont deja sur ce role."
                : "&7Ce role n'a aucune permission.";
    }

    @Override
    protected ItemStack entryItem(String perm) {
        List<String> lore = new ArrayList<>();
        lore.add("&7Role : &f" + roleId);
        lore.add("");
        lore.add(adding ? "&aClic pour ajouter cette permission" : "&cClic pour retirer cette permission");
        return Items.of(adding ? Material.LIME_DYE : Material.RED_DYE,
                (adding ? "&a+ &f" : "&c- &f") + perm, lore);
    }

    @Override
    protected void onEntryClick(String perm) {
        Fx.click(player);
        if (!module.editList(roleId, "permissions", perm, adding)) {
            plugin.msg().send(player, "roles.not-found", "role", roleId);
            return;
        }
        plugin.msg().send(player, "roles.edited", "role", roleId.toLowerCase(Locale.ROOT), "value", perm);
        reload();
        refresh();
    }

    @Override
    protected void renderFooter() {
        backButton(47, () -> new RolesGui.EditGui(plugin, module, player, roleId));
        set(50, Items.button(Material.NAME_TAG, "&e&lSaisir une permission",
                        List.of("&7Ecrire la permission a la main.", "", "&eClic pour saisir")),
                event -> {
                    Fx.click(player);
                    plugin.input().ask(player, adding
                            ? "Permission a ajouter ? (ex: nthcore.spawn)"
                            : "Permission a retirer ?", input -> {
                        String perm = input.trim();
                        if (perm.isEmpty()) {
                            new PermissionPickerGui(plugin, module, player, roleId, adding).open();
                            return;
                        }
                        if (module.editList(roleId, "permissions", perm, adding)) {
                            plugin.msg().send(player, "roles.edited", "role", roleId.toLowerCase(Locale.ROOT),
                                    "value", perm);
                        } else {
                            plugin.msg().send(player, "roles.not-found", "role", roleId);
                        }
                        new PermissionPickerGui(plugin, module, player, roleId, adding).open();
                    });
                });
    }
}
