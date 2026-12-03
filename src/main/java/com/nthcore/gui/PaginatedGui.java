package com.nthcore.gui;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Items;
import com.nthcore.core.Text;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Menu pagine standard : 6 lignes, contenu sur les lignes du milieu,
 * fleches precedente/suivante et resume de page en bas.
 */
public abstract class PaginatedGui<T> extends Gui {

    public static final List<Integer> CONTENT_SLOTS = List.of(
            9, 10, 11, 12, 13, 14, 15, 16, 17,
            18, 19, 20, 21, 22, 23, 24, 25, 26,
            27, 28, 29, 30, 31, 32, 33, 34, 35,
            36, 37, 38, 39, 40, 41, 42, 43, 44);

    private final List<Integer> slots;
    private final List<T> entries = new ArrayList<>();
    private int page;

    protected PaginatedGui(NTHCore plugin, Player player) {
        this(plugin, player, CONTENT_SLOTS);
    }

    protected PaginatedGui(NTHCore plugin, Player player, List<Integer> slots) {
        super(plugin, player);
        this.slots = slots;
    }

    protected abstract ItemStack entryItem(T entry);

    protected void onEntryClick(T entry) {
    }

    /** Variante avec le clic, pour distinguer clic simple, maj et clic droit. */
    protected void onEntryClick(T entry, InventoryClickEvent event) {
        onEntryClick(entry);
    }

    /** Elements fixes a dessiner avant la liste (titre, categories...). */
    protected void renderExtras() {
    }

    /** Ligne(s) supplementaires en haut si besoin ; par defaut aucune. */
    protected String pageLabel() {
        return "&7Page &b" + (page + 1) + "&7/&b" + (pages());
    }

    protected String emptyLabel() {
        return "&7Aucun element a afficher.";
    }

    public void setEntries(List<T> newEntries) {
        entries.clear();
        if (newEntries != null) {
            entries.addAll(newEntries);
        }
        if (page > maxPage()) {
            page = maxPage();
        }
    }

    public List<T> entries() {
        return entries;
    }

    public int page() {
        return page;
    }

    public int pages() {
        return Math.max(1, (entries.size() + slots.size() - 1) / slots.size());
    }

    protected int maxPage() {
        return pages() - 1;
    }

    protected int pageSize() {
        return slots.size();
    }

    @Override
    public final int rows() {
        return 6;
    }

    @Override
    public void render() {
        frame();
        renderExtras();
        for (int slot : slots) {
            clear(slot);
        }
        if (entries.isEmpty()) {
            set(22, Items.button(Material.COBWEB, "&7&lVide", List.of("&7" + Text.plain(emptyLabel()))));
        } else {
            int start = page * slots.size();
            for (int i = 0; i < slots.size(); i++) {
                int index = start + i;
                if (index >= entries.size()) {
                    break;
                }
                T entry = entries.get(index);
                set(slots.get(i), entryItem(entry), event -> {
                    Fx.click(player);
                    onEntryClick(entry, event);
                });
            }
        }
        set(45, page > 0 ? Items.button(Material.SPECTRAL_ARROW, "&b&lPage precedente",
                        List.of("&7Page &f" + page + "&7/&f" + pages()))
                        : Items.button(Material.GRAY_DYE, "&8Page precedente", List.of("&7Deja a la premiere page.")),
                event -> {
                    if (page > 0) {
                        page--;
                        Fx.page(player);
                        refresh();
                    }
                });
        set(49, Items.button(Material.BOOK, "&f&l" + Text.plain(pageLabel()),
                List.of("&7" + entries.size() + " element(s) au total.")));
        set(53, page < maxPage() ? Items.button(Material.SPECTRAL_ARROW, "&b&lPage suivante",
                        List.of("&7Page &f" + (page + 2) + "&7/&f" + pages()))
                        : Items.button(Material.GRAY_DYE, "&8Page suivante", List.of("&7Deja a la derniere page.")),
                event -> {
                    if (page < maxPage()) {
                        page++;
                        Fx.page(player);
                        refresh();
                    }
                });
        closeButton(48);
        renderFooter();
    }

    /** Boutons supplementaires (recherche, tri, retour). */
    protected void renderFooter() {
    }
}
