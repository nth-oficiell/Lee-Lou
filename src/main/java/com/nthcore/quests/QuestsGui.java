package com.nthcore.quests;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Items;
import com.nthcore.core.Text;
import com.nthcore.gui.PaginatedGui;
import org.bukkit.Material;
import org.bukkit.entity.EntityType;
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

        set(0, Items.button(Material.COMPASS, (filter == Filter.ALL ? "&e&l» " : "&7") + "Toutes les quêtes",
                        List.of("&7Afficher toutes les quêtes.")),
                event -> switchFilter(Filter.ALL));
        set(1, Items.button(Material.CLOCK, (filter == Filter.DAILY ? "&e&l» " : "&7") + "Quotidiennes",
                        List.of("&7Quêtes du jour.",
                                "&7Reset dans &f" + Text.duration(module.millisUntilReset(QuestDef.Period.DAILY)))),
                event -> switchFilter(Filter.DAILY));
        set(2, Items.button(Material.MAP, (filter == Filter.WEEKLY ? "&e&l» " : "&7") + "Hebdomadaires",
                        List.of("&7Quêtes de la semaine.",
                                "&7Reset dans &f" + Text.duration(module.millisUntilReset(QuestDef.Period.WEEKLY)))),
                event -> switchFilter(Filter.WEEKLY));
        set(7, Items.button(Material.BOOK, "&b&lProgression",
                List.of("&7Quêtes quotidiennes : &f" + module.quests().stream()
                                .filter(q -> q.period() == QuestDef.Period.DAILY).count(),
                        "&7Quêtes hebdomadaires : &f" + module.quests().stream()
                                .filter(q -> q.period() == QuestDef.Period.WEEKLY).count(),
                        "",
                        "&7Reset quotidien dans &f" + Text.duration(module.millisUntilReset(QuestDef.Period.DAILY)),
                        "&7Reset hebdomadaire dans &f" + Text.duration(module.millisUntilReset(QuestDef.Period.WEEKLY)))));
        set(8, Items.button(Material.NETHER_STAR, "&b&lMenu principal",
                        List.of("&7Retourner au menu central.")),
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
        double ratio = (double) current / (double) Math.max(1, quest.target());

        List<String> lore = new ArrayList<>();
        lore.add("&8" + (quest.period() == QuestDef.Period.DAILY ? "Quête quotidienne" : "Quête hebdomadaire"));
        lore.add("");
        lore.addAll(quest.lore());
        if (!quest.lore().isEmpty()) {
            lore.add("");
        }
        if (!quest.materials().isEmpty()) {
            List<String> names = new ArrayList<>();
            for (Material material : quest.materials()) {
                names.add(Text.niceMaterial(material.name()));
            }
            lore.add("&7Objets : &f" + String.join(", ", names));
        }
        if (!quest.mobs().isEmpty()) {
            List<String> names = new ArrayList<>();
            for (EntityType type : quest.mobs()) {
                names.add(Text.niceMaterial(type.name()));
            }
            lore.add("&7Cibles : &f" + String.join(", ", names));
        }
        lore.add("&7Progression : &f" + current + "&7/&f" + quest.target());
        lore.add(Text.bar(ratio, 20, "&a", "&8"));
        lore.add("");
        lore.add("&7Recompense : &e" + Text.money(quest.money()) + " &7+ &b" + quest.xp() + " XP");
        lore.add("");
        if (collected) {
            lore.add("&a&l✔ Récompense récupérée");
        } else if (done) {
            lore.add("&e&l➜ Clique pour récupérer");
        } else {
            lore.add("&7En cours... &8(" + Math.round(ratio * 100) + "%)");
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
