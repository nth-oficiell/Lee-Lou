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
 * Menu pagine compact : 5 lignes. Ligne 0 libre pour l'en-tete (extras), lignes
 * 1 a 3 pour le contenu (7 objets par ligne, 21 par page) et ligne 4 pour la
 * navigation (precedent 36, fermer 39, page 40, suivant 44). Les boutons
 * supplementaires vont dans les emplacements libres de la ligne 4 : 37, 38,
 * 41, 42 et 43. Le contenu de chaque ligne est centre horizontalement.
 */
public abstract class PaginatedGui<T> extends Gui {

    protected static final int PER_ROW = 7;
    protected static final int CONTENT_ROWS = 3;
    /** Nombre maximal d'elements par page. */
    public static final int PAGE_SIZE = PER_ROW * CONTENT_ROWS;

    private final List<T> entries = new ArrayList<>();
    private int page;

    protected PaginatedGui(NTHCore plugin, Player player) {
        super(plugin, player);
    }

    protected abstract ItemStack entryItem(T entry);

    protected void onEntryClick(T entry) {
    }

    /** Variante avec le clic, pour distinguer clic simple, maj et clic droit. */
    protected void onEntryClick(T entry, InventoryClickEvent event) {
        onEntryClick(entry);
    }

    /** Elements fixes a dessiner avant la liste (titre, categories... en ligne 0). */
    protected void renderExtras() {
    }

    protected String pageLabel() {
        return "&7Page &b" + (page + 1) + "&7/&b" + pages();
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
        return Math.max(1, (entries.size() + PAGE_SIZE - 1) / PAGE_SIZE);
    }

    protected int maxPage() {
        return pages() - 1;
    }

    protected int pageSize() {
        return PAGE_SIZE;
    }

    @Override
    public final int rows() {
        return CONTENT_ROWS + 2;
    }

    @Override
    public void render() {
        frame();
        renderExtras();
        for (int slot = 9; slot < 45; slot++) {
            clear(slot);
        }

        int start = page * PAGE_SIZE;
        int shown = Math.min(PAGE_SIZE, Math.max(0, entries.size() - start));
        if (shown == 0) {
            set(22, Items.button(Material.COBWEB, "&7&lVide", List.of("&7" + Text.plain(emptyLabel()))));
        } else {
            int rowsUsed = (shown + PER_ROW - 1) / PER_ROW;
            // Une rangee seule (ou deux) est posee au centre des lignes 1 a 3.
            int firstRow = rowsUsed <= 2 ? 2 : 1;
            int index = 0;
            for (int r = 0; r < rowsUsed; r++) {
                int count = Math.min(PER_ROW, shown - index);
                int[] slots = centeredSlots(firstRow + r, count);
                for (int i = 0; i < count; i++) {
                    T entry = entries.get(start + index);
                    set(slots[i], entryItem(entry), event -> {
                        Fx.click(player);
                        onEntryClick(entry, event);
                    });
                    index++;
                }
            }
        }
        frame();

        set(36, page > 0 ? Items.button(Material.SPECTRAL_ARROW, "&b&lPage precedente",
                        List.of("&7Page &f" + page + "&7/&f" + pages()))
                        : Items.button(Material.GRAY_DYE, "&8Page precedente", List.of("&7Premiere page.")),
                event -> {
                    if (page > 0) {
                        page--;
                        Fx.page(player);
                        refresh();
                    }
                });
        closeButton(39);
        set(40, Items.button(Material.BOOK, "&f&l" + Text.plain(pageLabel()),
                List.of("&7" + entries.size() + " element(s)")));
        set(44, page < maxPage() ? Items.button(Material.SPECTRAL_ARROW, "&b&lPage suivante",
                        List.of("&7Page &f" + (page + 2) + "&7/&f" + pages()))
                        : Items.button(Material.GRAY_DYE, "&8Page suivante", List.of("&7Derniere page.")),
                event -> {
                    if (page < maxPage()) {
                        page++;
                        Fx.page(player);
                        refresh();
                    }
                });
        renderFooter();
    }

    /** Boutons supplementaires (recherche, tri, retour) dans les slots libres de la ligne 4. */
    protected void renderFooter() {
    }
}
