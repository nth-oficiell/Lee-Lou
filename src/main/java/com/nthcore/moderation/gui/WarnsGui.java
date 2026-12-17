package com.nthcore.moderation.gui;

import com.nthcore.NTHCore;
import com.nthcore.core.Items;
import com.nthcore.core.Text;
import com.nthcore.gui.PaginatedGui;
import com.nthcore.model.Sanction;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** GUI des avertissements avec suppression individuelle. */
public final class WarnsGui extends PaginatedGui<Sanction> {

    private final UUID target;
    private final String targetName;

    public WarnsGui(NTHCore plugin, Player player, UUID target, String targetName) {
        super(plugin, player);
        this.target = target;
        this.targetName = targetName;
        reload();
    }

    private void reload() {
        if (target == null) {
            setEntries(plugin.sanctionsDao().allByType(Sanction.SanctionType.WARN));
        } else {
            setEntries(plugin.sanctionsDao().history(target, Sanction.SanctionType.WARN));
        }
    }

    @Override
    public String title() {
        return target == null ? "&8» &e&lAvertissements" : "&8» &e&lAvertissements &8• &f" + targetName;
    }

    @Override
    protected ItemStack entryItem(Sanction sanction) {
        List<String> lore = new ArrayList<>();
        lore.add("&8#" + sanction.id());
        lore.add("&7Joueur : &f" + (sanction.targetName() == null ? "?" : sanction.targetName()));
        lore.add("&7Raison : &f" + (sanction.reason() == null || sanction.reason().isBlank()
                ? "Non precisee" : sanction.reason()));
        lore.add("&7Par : &f" + (sanction.staff() == null ? "Console" : sanction.staff()));
        lore.add("&7Date : &f" + Text.date(sanction.created()));
        lore.add("");
        lore.add("&cClic pour supprimer cet avertissement");
        return Items.of(Material.PAPER, "&eAvertissement &f#" + sanction.id(), lore);
    }

    @Override
    protected void onEntryClick(Sanction sanction) {
        if (plugin.sanctionsDao().delete(sanction.id())) {
            plugin.msg().send(player, "moderation.warns.removed", "id", sanction.id(),
                    "player", sanction.targetName() == null ? "?" : sanction.targetName());
        } else {
            plugin.msg().send(player, "moderation.warns.not-found", "id", sanction.id());
        }
        reload();
        refresh();
    }

    @Override
    protected String emptyLabel() {
        return plugin.msg().text("moderation.warns.empty");
    }

    @Override
    protected void renderExtras() {
        set(4, Items.of(Material.BELL, "&e&lAvertissements",
                List.of("&7Total : &f" + entries().size() + " avertissement(s)",
                        "&7Clic sur un avertissement pour le supprimer.")));
    }
}
