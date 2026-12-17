package com.nthcore.roles;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Items;
import com.nthcore.core.Text;
import com.nthcore.gui.Gui;
import com.nthcore.gui.PaginatedGui;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Editeur de roles en jeu : liste des roles, creation et edition. */
public final class RolesGui extends PaginatedGui<RolesModule.RoleDef> {

    private final RolesModule module;

    public RolesGui(NTHCore plugin, RolesModule module, Player player) {
        super(plugin, player);
        this.module = module;
        reload();
    }

    private void reload() {
        setEntries(new ArrayList<>(module.definitions().values()));
    }

    @Override
    public String title() {
        return "&8» &b&lEditeur de roles";
    }

    @Override
    protected ItemStack entryItem(RolesModule.RoleDef def) {
        List<String> lore = new ArrayList<>();
        lore.add("&7Prefixe : " + Text.color(def.prefix()));
        lore.add("&7Poids : &f" + def.weight());
        lore.add("&7Par defaut : " + (def.defaultRole() ? "&aoui" : "&cnon"));
        lore.add("&7Permissions : &f" + def.permissions().size());
        lore.add("&7Heritage : &f" + (def.inherit().isEmpty() ? "aucun" : String.join(", ", def.inherit())));
        lore.add("");
        lore.add("&eClic pour editer");
        return Items.of(Material.NAME_TAG, "&b&l" + def.id(), lore);
    }

    @Override
    protected void onEntryClick(RolesModule.RoleDef def) {
        new EditGui(plugin, module, player, def.id()).open();
    }

    @Override
    protected void renderFooter() {
        set(51, Items.button(Material.EMERALD, "&a&lCreer un role",
                        List.of("&7Creer un nouveau role sans editer le YAML.", "", "&eClic pour saisir l'identifiant")),
                event -> {
                    Fx.click(player);
                    plugin.input().ask(player, "Identifiant du nouveau role ? (ex: helper)", id -> {
                        String clean = id.trim().toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9_-]", "");
                        if (clean.isEmpty()) {
                            plugin.msg().send(player, "roles.invalid-id");
                            return;
                        }
                        if (!module.createRole(clean, "&7" + clean)) {
                            plugin.msg().send(player, "roles.already", "role", clean);
                            return;
                        }
                        plugin.msg().send(player, "roles.created", "role", clean);
                        new EditGui(plugin, module, player, clean).open();
                    });
                });
    }

    /** Edition d'un role : prefixe, poids, defaut, permissions, heritage, suppression. */
    public static final class EditGui extends Gui {

        private final RolesModule module;
        private final String roleId;

        public EditGui(NTHCore plugin, RolesModule module, Player player, String roleId) {
            super(plugin, player);
            this.module = module;
            this.roleId = roleId;
        }

        @Override
        public String title() {
            return "&8» &b&lRole &8• &f" + roleId;
        }

        @Override
        public int rows() {
            return 4;
        }

        @Override
        public void render() {
            frame();
            RolesModule.RoleDef def = module.definition(roleId);
            if (def == null) {
                closeButton(31);
                return;
            }
            set(10, Items.button(Material.PAPER, "&e&lPrefixe",
                            List.of("&7Prefixe actuel : " + Text.color(def.prefix()),
                                    "&7Supporte &f<gradient:#ff0000:#00ff00>texte</gradient>",
                                    "&7et les codes &f&#RRGGBB&7.",
                                    "", "&eClic pour modifier")),
                    event -> {
                        Fx.click(player);
                        plugin.input().ask(player, "Nouveau prefixe pour " + roleId + " ?", input -> {
                            module.setPrefix(roleId, input);
                            plugin.msg().send(player, "roles.prefix-set", "role", roleId,
                                    "prefix", Text.color(input));
                            new EditGui(plugin, module, player, roleId).open();
                        });
                    });
            set(11, Items.button(Material.EXPERIENCE_BOTTLE, "&b&lPoids",
                            List.of("&7Poids actuel : &f" + def.weight(),
                                    "&7Le role de poids le plus eleve gagne.",
                                    "", "&eClic pour modifier")),
                    event -> {
                        Fx.click(player);
                        plugin.input().ask(player, "Nouveau poids pour " + roleId + " ? (nombre)", input -> {
                            try {
                                int weight = Integer.parseInt(input.trim());
                                module.setWeight(roleId, weight);
                                plugin.msg().send(player, "roles.edited", "role", roleId, "value", weight);
                                new EditGui(plugin, module, player, roleId).open();
                            } catch (NumberFormatException e) {
                                plugin.msg().send(player, "general.invalid-number");
                            }
                        });
                    });
            set(12, Items.button(def.defaultRole() ? Material.BEACON : Material.GLASS,
                            "&d&lRole par defaut : " + (def.defaultRole() ? "&aoui" : "&cnon"),
                            List.of("&7Donne ce role a tous les joueurs.", "", "&eClic pour basculer")),
                    event -> {
                        Fx.click(player);
                        module.setDefaultRole(roleId, !def.defaultRole());
                        plugin.msg().send(player, "roles.edited", "role", roleId,
                                "value", !def.defaultRole() ? "defaut" : "non-defaut");
                        refresh();
                    });
            set(13, Items.button(Material.TNT, "&c&lSupprimer le role",
                            List.of("&7Supprime le role de roles.yml", "&7et retire des joueurs.",
                                    "", "&eClic pour confirmer")),
                    event -> {
                        Fx.click(player);
                        plugin.input().ask(player, "Tape 'confirmer' pour supprimer le role " + roleId, input -> {
                            if (input.equalsIgnoreCase("confirmer") || input.equalsIgnoreCase("oui")) {
                                module.deleteRole(roleId);
                                plugin.msg().send(player, "roles.deleted", "role", roleId);
                                new RolesGui(plugin, module, player).open();
                            } else {
                                plugin.msg().send(player, "general.cancelled");
                            }
                        });
                    });
            set(14, Items.of(Material.BOOK, "&f&lResume",
                    List.of("&7Permissions : &f" + def.permissions().size(),
                            "&7Heritage : &f" + (def.inherit().isEmpty() ? "aucun" : String.join(", ", def.inherit())),
                            "&7Prefixe : " + Text.color(def.prefix()))));

            set(15, Items.button(Material.EMERALD, "&a&lLimites",
                            List.of("&7Homes, kits par jour et annonces AH.",
                                    "&7Modifie les limites de ce role.", "", "&eClic pour editer")),
                    event -> {
                        Fx.click(player);
                        new RoleLimitsGui(plugin, module, player, roleId).open();
                    });
            set(20, Items.button(Material.LIME_DYE, "&a&lAjouter une permission",
                            List.of("&7Ajoute une permission au role.", "", "&eClic pour saisir")),
                    event -> {
                        Fx.click(player);
                        plugin.input().ask(player, "Permission a ajouter ? (ex: nthcore.spawn)", input -> {
                            String perm = input.trim();
                            module.editList(roleId, "permissions", perm, true);
                            plugin.msg().send(player, "roles.edited", "role", roleId, "value", perm);
                            new EditGui(plugin, module, player, roleId).open();
                        });
                    });
            set(21, Items.button(Material.RED_DYE, "&c&lRetirer une permission",
                            List.of("&7Retire une permission du role.", "", "&eClic pour saisir")),
                    event -> {
                        Fx.click(player);
                        plugin.input().ask(player, "Permission a retirer ?", input -> {
                            String perm = input.trim();
                            module.editList(roleId, "permissions", perm, false);
                            plugin.msg().send(player, "roles.edited", "role", roleId, "value", perm);
                            new EditGui(plugin, module, player, roleId).open();
                        });
                    });
            set(22, Items.button(Material.EMERALD, "&a&lAjouter un heritage",
                            List.of("&7Herite des permissions d'un autre role.", "", "&eClic pour saisir")),
                    event -> {
                        Fx.click(player);
                        plugin.input().ask(player, "Role parent a ajouter ?", input -> {
                            String parent = input.trim().toLowerCase(java.util.Locale.ROOT);
                            if (module.definition(parent) == null) {
                                plugin.msg().send(player, "roles.not-found", "role", parent);
                                return;
                            }
                            module.editList(roleId, "inherit", parent, true);
                            plugin.msg().send(player, "roles.edited", "role", roleId, "value", parent);
                            new EditGui(plugin, module, player, roleId).open();
                        });
                    });
            set(23, Items.button(Material.REDSTONE, "&c&lRetirer un heritage",
                            List.of("&7Retire un role parent.", "", "&eClic pour saisir")),
                    event -> {
                        Fx.click(player);
                        plugin.input().ask(player, "Role parent a retirer ?", input -> {
                            String parent = input.trim().toLowerCase(java.util.Locale.ROOT);
                            module.editList(roleId, "inherit", parent, false);
                            plugin.msg().send(player, "roles.edited", "role", roleId, "value", parent);
                            new EditGui(plugin, module, player, roleId).open();
                        });
                    });

            backButton(30, () -> new RolesGui(plugin, module, player));
            closeButton(32);
        }
    }
}
