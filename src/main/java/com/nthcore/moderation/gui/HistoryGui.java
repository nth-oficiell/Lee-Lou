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

/** Historique complet des sanctions d'un joueur. */
public final class HistoryGui extends PaginatedGui<Sanction> {

    private final UUID target;
    private final String targetName;

    public HistoryGui(NTHCore plugin, Player player, UUID target, String targetName) {
        super(plugin, player);
        this.target = target;
        this.targetName = targetName;
        setEntries(plugin.sanctionsDao().history(target));
    }

    @Override
    public String title() {
        return "&8» &cSanctions &8• &f" + targetName;
    }

    @Override
    protected ItemStack entryItem(Sanction sanction) {
        boolean active = sanction.currentlyActive();
        Material material = switch (sanction.type()) {
            case BAN, IPBAN -> Material.BARRIER;
            case MUTE -> Material.BELL;
            case KICK -> Material.LEATHER_BOOTS;
            case FREEZE -> Material.ICE;
            case WARN -> Material.PAPER;
        };
        List<String> lore = new ArrayList<>();
        lore.add("&8#" + sanction.id() + " &8• &7" + (active ? "&aActive" : "&8Terminée"));
        lore.add("");
        lore.add("&7Raison : &f" + (sanction.reason() == null || sanction.reason().isBlank()
                ? "Non précisée" : sanction.reason()));
        lore.add("&7Modérateur : &f" + (sanction.staff() == null ? "Console" : sanction.staff()));
        lore.add("&7Date : &f" + Text.date(sanction.created()));
        lore.add("&7Durée : &f" + sanction.durationLabel());
        if (sanction.expiresAt() != null && active) {
            lore.add("&7Restant : &c" + sanction.remainingLabel());
        }
        if (sanction.ip() != null) {
            lore.add("&7IP : &8" + (player.hasPermission("nthcore.mod.ipview") ? sanction.ip() : "•••.•••.•••.•••"));
        }
        return Items.of(material, "&c" + sanction.type().name(), lore);
    }

    @Override
    protected String emptyLabel() {
        return plugin.msg().text("moderation.history.empty");
    }

    @Override
    protected void renderExtras() {
        set(4, Items.head(target, "&c&l" + targetName, List.of(
                "&7Historique des sanctions",
                "",
                "&7Total : &f" + entries().size() + " sanction(s)")));
    }

}
