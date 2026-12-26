package com.nthcore.quests;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Items;
import com.nthcore.core.Text;
import com.nthcore.gui.PaginatedGui;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Interface des quetes, filtrable par periode. */
public final class QuestsGui extends PaginatedGui<QuestDef> {

    private enum Filter {
        ALL, DAILY, WEEKLY
    }

    private final QuestsModule module;
    private final Map<String, Integer> progress = new HashMap<>();
    private final Set<String> claimed = new HashSet<>();
    private Filter filter = Filter.ALL;

    public QuestsGui(NTHCore plugin, QuestsModule module, Player player) {
        super(plugin, player);
        this.module = module;
        applyFilter();
    }

    @Override
    public String title() {
        return "&8» &b&lQuêtes";
    }

    private void applyFilter() {
        List<QuestDef> list = new ArrayList<>();
        for (QuestDef quest : module.quests()) {
            if (filter == Filter.ALL
                    || (filter == Filter.DAILY && quest.period() == QuestDef.Period.DAILY)
                    || (filter == Filter.WEEKLY && quest.period() == QuestDef.Period.WEEKLY)) {
                list.add(quest);
            }
        }
        setEntries(list);
    }

    @Override
    protected void renderExtras() {
        progress.clear();
        claimed.clear();
        var uuid = player.getUniqueId();
        for (QuestDef.Period period : QuestDef.Period.values()) {
            Map<String, Integer> values = module.progressMap(uuid, period);
            for (QuestDef quest : module.quests()) {
                if (quest.period() != period) {
                    continue;
                }
                progress.put(quest.id(), Math.min(quest.target(), values.getOrDefault(quest.id(), 0)));
            }
            claimed.addAll(module.claimedSet(uuid, period));
        }

        // Filtres centres sur la ligne 0.
        int[] filters = centeredSlots(0, 3);
        set(filters[0], Items.button(Material.COMPASS, (filter == Filter.ALL ? "&e&l» " : "&7") + "Toutes les quêtes",
                        List.of()),
                event -> switchFilter(Filter.ALL));
        set(filters[1], Items.button(Material.CLOCK, (filter == Filter.DAILY ? "&e&l» " : "&7") + "Quotidiennes",
                        List.of("&7Reset dans &f" + Text.duration(module.millisUntilReset(QuestDef.Period.DAILY)))),
                event -> switchFilter(Filter.DAILY));
        set(filters[2], Items.button(Material.MAP, (filter == Filter.WEEKLY ? "&e&l» " : "&7") + "Hebdomadaires",
                        List.of("&7Reset dans &f" + Text.duration(module.millisUntilReset(QuestDef.Period.WEEKLY)))),
                event -> switchFilter(Filter.WEEKLY));
    }

    @Override
    protected void renderFooter() {
        long dailyCount = module.quests().stream()
                .filter(q -> q.period() == QuestDef.Period.DAILY).count();
        long weeklyCount = module.quests().stream()
                .filter(q -> q.period() == QuestDef.Period.WEEKLY).count();
        set(37, Items.button(Material.BOOK, "&b&lProgression", List.of(
                "&7Quotidiennes : &f" + dailyCount + " &8• &7Reset dans &f"
                        + Text.duration(module.millisUntilReset(QuestDef.Period.DAILY)),
                "&7Hebdomadaires : &f" + weeklyCount + " &8• &7Reset dans &f"
                        + Text.duration(module.millisUntilReset(QuestDef.Period.WEEKLY)))));
        set(43, Items.button(Material.NETHER_STAR, "&b&lMenu principal", List.of()),
                event -> {
                    Fx.click(player);
                    var menu = plugin.guis().menu(player);
                    if (menu != null) {
                        menu.open();
                    } else {
                        player.closeInventory();
                    }
                });
    }

    private void switchFilter(Filter next) {
        if (filter == next) {
            return;
        }
        filter = next;
        Fx.click(player);
        applyFilter();
        refresh();
    }

    @Override
    protected ItemStack entryItem(QuestDef quest) {
        int current = progress.getOrDefault(quest.id(), 0);
        boolean done = current >= quest.target();
        boolean collected = claimed.contains(quest.id());
        String period = quest.period() == QuestDef.Period.DAILY ? "Quotidienne" : "Hebdomadaire";

        List<String> lore = new ArrayList<>(quest.lore());
        lore.add("&7Progression : &f" + current + "&7/&f" + quest.target() + " &8• &7" + period);
        lore.add("&7Recompense : &e" + Text.money(quest.money()) + " &7+ &b" + quest.xp() + " XP");
        if (collected) {
            lore.add("&a&l✔ Récompense récupérée");
        } else if (done) {
            lore.add("&e&l➜ Clique pour récupérer");
        }

        Material icon = done && !collected ? Material.LIME_DYE : quest.icon();
        return Items.of(icon, quest.name(), lore, 1, done && !collected);
    }

    @Override
    protected void onEntryClick(QuestDef quest) {
        int current = progress.getOrDefault(quest.id(), 0);
        boolean collected = claimed.contains(quest.id());
        if (collected) {
            plugin.msg().send(player, "quests.already");
            Fx.error(player);
            return;
        }
        if (current < quest.target()) {
            plugin.msg().send(player, "quests.progress", "quest", Text.plain(quest.name()),
                    "progress", current, "target", quest.target());
            Fx.error(player);
            return;
        }
        if (module.claim(player, quest)) {
            refresh();
        }
    }

    @Override
    protected String emptyLabel() {
        return "&7Aucune quête dans cette période.";
    }
}
