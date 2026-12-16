package com.nthcore.auction.gui;

import com.nthcore.NTHCore;
import com.nthcore.auction.AuctionModule;
import com.nthcore.core.Fx;
import com.nthcore.core.Items;
import com.nthcore.core.Text;
import com.nthcore.gui.PaginatedGui;
import com.nthcore.model.Listing;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Parcours de l'hotel des ventes, avec categories et tri. */
public final class AuctionGui extends PaginatedGui<Listing> {

    private final AuctionModule module;
    private final String query;
    private Category category = Category.TOUS;
    private SortMode sort = SortMode.RECENT;
    private boolean affordableOnly;

    public AuctionGui(NTHCore plugin, Player player, AuctionModule module, String query) {
        super(plugin, player);
        this.module = module;
        this.query = query;
        reloadEntries();
    }

    public void reloadEntries() {
        List<Listing> base = query == null || query.isBlank() ? module.browse() : module.search(query);
        List<Listing> filtered = new ArrayList<>();
        for (Listing listing : base) {
            ItemStack item = module.itemOf(listing);
            if (item != null && category.matches(item.getType())) {
                filtered.add(listing);
            }
        }
        if (affordableOnly) {
            long balance = plugin.economy().balance(player.getUniqueId());
            filtered.removeIf(listing -> listing.price() > balance);
        }
        switch (sort) {
            case PRICE_ASC -> filtered.sort(Comparator.comparingLong(Listing::price));
            case PRICE_DESC -> filtered.sort(Comparator.comparingLong(Listing::price).reversed());
            case NAME -> filtered.sort(Comparator.comparing(listing -> {
                ItemStack item = module.itemOf(listing);
                return item == null ? "" : item.getType().name();
            }));
            default -> {
            }
        }
        setEntries(filtered);
    }

    @Override
    public String title() {
        return "&8» &6&lHotel des ventes";
    }

    @Override
    protected String emptyLabel() {
        return query == null ? "Aucune annonce en vente." : "Aucune annonce pour cette recherche.";
    }

    @Override
    protected ItemStack entryItem(Listing listing) {
        ItemStack base = module.itemOf(listing);
        if (base == null) {
            return Items.of(Material.BARRIER, "&cAnnonce illisible",
                    List.of("&7Signale cette annonce au staff.", "&8#" + listing.id()));
        }
        ItemStack display = base.clone();
        ItemMeta meta = display.getItemMeta();
        if (meta != null) {
            List<String> lore = meta.hasLore() && meta.getLore() != null
                    ? new ArrayList<>(meta.getLore()) : new ArrayList<>();
            lore.add("");
            lore.add("&8Annonce #" + listing.id());
            lore.add("&7Vendeur : &b" + listing.sellerName());
            lore.add("&7Prix : &6" + Text.money(listing.price()));
            lore.add("&7Expire dans : &f" + listing.remainingLabel());
            lore.add("");
            lore.add("&eClic : &7acheter cet objet");
            meta.setLore(Text.color(lore));
            display.setItemMeta(meta);
        }
        return display;
    }

    @Override
    protected void renderExtras() {
        set(2, Items.button(Material.HOPPER,
                        "&e&lCatégorie : &f" + category.label(),
                        List.of("&7Filtrer les annonces par type d'objet.",
                                "",
                                "&7Catégorie actuelle : &f" + category.label(),
                                "&eClic pour changer")),
                event -> {
                    Fx.click(player);
                    category = category.next();
                    reloadEntries();
                    refresh();
                });
        set(4, Items.button(Material.COMPARATOR,
                        "&b&lTri : &f" + sort.label(),
                        List.of("&7Changer l'ordre d'affichage.",
                                "",
                                "&7Tri actuel : &f" + sort.label(),
                                "&eClic pour changer")),
                event -> {
                    Fx.click(player);
                    sort = sort.next();
                    reloadEntries();
                    refresh();
                });
        set(6, Items.button(affordableOnly ? Material.LIME_DYE : Material.GRAY_DYE,
                        "&a&lFiltre : &f" + (affordableOnly ? "abordable" : "tous"),
                        List.of("&7N'afficher que les annonces",
                                "&7que tu peux payer.",
                                "",
                                "&7Filtre actuel : &f" + (affordableOnly ? "abordable" : "tous"),
                                "&eClic pour changer")),
                event -> {
                    Fx.click(player);
                    affordableOnly = !affordableOnly;
                    reloadEntries();
                    refresh();
                });
    }

    @Override
    protected void onEntryClick(Listing listing) {
        module.buy(player, listing.id());
        reloadEntries();
        refresh();
    }

    @Override
    protected void renderFooter() {
        set(46, Items.button(Material.COMPASS, "&b&lMenu principal",
                        List.of("&7Retourner au menu central.")),
                event -> {
                    Fx.click(player);
                    player.closeInventory();
                    player.performCommand("menu");
                });
        set(47, Items.button(Material.CHEST, "&b&lMes ventes",
                        List.of("&7Gerer et récupérer tes annonces.", "", "&eClic pour ouvrir")),
                event -> {
                    Fx.click(player);
                    module.openOwn(player);
                });
        set(50, Items.button(Material.EMERALD, "&a&lMettre en vente",
                        List.of("&7Tiens un objet en main,", "&7puis indique ton prix.", "",
                                "&eClic pour lancer la vente")),
                event -> {
                    Fx.click(player);
                    player.closeInventory();
                    player.performCommand("ah vendre");
                });
        set(51, Items.button(Material.SPYGLASS, "&e&lRechercher",
                        List.of("&7Filtrer les annonces par nom.", "", "&eClic pour saisir un nom")),
                event -> {
                    Fx.click(player);
                    plugin.input().ask(player, plugin.msg().raw("ah.search.prompt"), input ->
                            new AuctionGui(plugin, player, module, input).open());
                });
        set(52, Items.button(Material.MAP, "&6&lHistorique",
                        List.of("&7Tes ventes et achats recents.", "", "&eClic pour ouvrir")),
                event -> {
                    Fx.click(player);
                    module.openHistory(player);
                });
    }

    private enum SortMode {
        RECENT("plus récentes"),
        PRICE_ASC("prix croissant"),
        PRICE_DESC("prix décroissant"),
        NAME("nom A-Z");

        private final String label;

        SortMode(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }

        public SortMode next() {
            SortMode[] values = values();
            return values[(ordinal() + 1) % values.length];
        }
    }

    /** Catégories simples derivees du materiau, sans configuration supplementaire. */
    private enum Category {
        TOUS("Tous"),
        BLOCS("Blocs"),
        COMBAT("Combat"),
        NOURRITURE("Nourriture"),
        OUTILS("Outils"),
        DIVERS("Divers");

        private final String label;

        Category(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }

        public Category next() {
            Category[] values = values();
            return values[(ordinal() + 1) % values.length];
        }

        public boolean matches(Material material) {
            String name = material.name().toUpperCase(Locale.ROOT);
            return switch (this) {
                case TOUS -> true;
                case BLOCS -> material.isBlock();
                case NOURRITURE -> material.isEdible();
                case COMBAT -> name.contains("SWORD") || name.contains("AXE") || name.contains("BOW")
                        || name.contains("HELMET") || name.contains("CHESTPLATE") || name.contains("LEGGINGS")
                        || name.contains("BOOTS") || name.equals("SHIELD") || name.equals("TOTEM_OF_UNDYING")
                        || name.equals("END_CRYSTAL") || name.equals("ARROW") || name.equals("TRIDENT")
                        || name.equals("RESPAWN_ANCHOR") || name.equals("OBSIDIAN");
                case OUTILS -> name.contains("PICKAXE") || name.contains("SHOVEL") || name.contains("HOE")
                        || name.equals("SHEARS") || name.equals("FISHING_ROD") || name.equals("FLINT_AND_STEEL")
                        || name.equals("ELYTRA") || name.equals("BUCKET") || name.equals("WATER_BUCKET")
                        || name.equals("LAVA_BUCKET");
                case DIVERS -> !material.isBlock() && !material.isEdible();
            };
        }
    }
}
