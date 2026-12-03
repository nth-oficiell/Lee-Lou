package com.nthcore.profile;

import com.nthcore.NTHCore;
import com.nthcore.core.Items;
import com.nthcore.core.Text;
import com.nthcore.gui.PaginatedGui;
import com.nthcore.model.Account;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Locale;

/** Classements du serveur. */
public final class LeaderboardGui extends PaginatedGui<Account> {

    private final String type;

    public LeaderboardGui(NTHCore plugin, Player player, String type) {
        super(plugin, player);
        this.type = normalize(type);
        setEntries(plugin.economy().top(column(), 50));
    }

    private String normalize(String input) {
        return switch (input == null ? "" : input.toLowerCase(Locale.ROOT)) {
            case "kills", "kill", "pvp" -> "kills";
            case "temps", "time", "playtime" -> "temps";
            case "niveau", "level", "xp" -> "niveau";
            default -> "richesse";
        };
    }

    private String column() {
        return switch (type) {
            case "kills" -> "kills";
            case "temps" -> "playtime";
            case "niveau" -> "xp";
            default -> "balance";
        };
    }

    private String label() {
        return switch (type) {
            case "kills" -> "&c&lKills";
            case "temps" -> "&7&lTemps de jeu";
            case "niveau" -> "&b&lNiveaux";
            default -> "&6&lRichesse";
        };
    }

    private String value(Account account) {
        return switch (type) {
            case "kills" -> "&c" + account.kills + " kills";
            case "temps" -> "&f" + Text.duration(account.playtime * 1000L);
            case "niveau" -> "&bNiveau " + account.level;
            default -> "&a" + Text.money(account.balance);
        };
    }

    @Override
    public String title() {
        return "&8» " + label();
    }

    @Override
    protected ItemStack entryItem(Account account) {
        int rank = entries().indexOf(account) + 1;
        String name = account.name == null || account.name.isBlank() ? "Inconnu" : account.name;
        Material icon = switch (rank) {
            case 1 -> Material.GOLD_BLOCK;
            case 2 -> Material.IRON_BLOCK;
            case 3 -> Material.COPPER_BLOCK;
            default -> Material.PLAYER_HEAD;
        };
        List<String> lore = List.of(
                "&8Rang #" + rank,
                "",
                "&7Valeur : " + value(account),
                "",
                "&eClic pour ouvrir le profil");
        if (icon == Material.PLAYER_HEAD) {
            return Items.head(account.uuid, "&e#" + rank + " &f" + name, lore);
        }
        return Items.of(icon, "&6#" + rank + " &f" + name, lore, 1, rank == 1);
    }

    @Override
    protected void onEntryClick(Account account) {
        new ProfileGui(plugin, player, account.uuid).open();
    }

    @Override
    protected void renderFooter() {
        closeButton(45);
        backButton(48, () -> new ProfileGui(plugin, player, player.getUniqueId()));
        set(50, Items.button(Material.NAME_TAG, "&e&lChanger de classement",
                        List.of("&7Richesse, kills, temps, niveau.", "", "&eClic pour changer")),
                event -> {
                    String next = switch (type) {
                        case "richesse" -> "kills";
                        case "kills" -> "temps";
                        case "temps" -> "niveau";
                        default -> "richesse";
                    };
                    new LeaderboardGui(plugin, player, next).open();
                });
    }
}
