package com.nthcore.rewards;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Items;
import com.nthcore.core.Module;
import com.nthcore.core.Text;
import com.nthcore.rewards.gui.CalendarGui;
import com.nthcore.rewards.gui.DailyGui;
import com.nthcore.rewards.gui.RewardsMenuGui;
import org.bukkit.entity.Player;

/** Module recompenses : quotidienne, calendrier de l'Avent et menu central. */
public final class RewardsModule implements Module {

    private final NTHCore plugin;
    private DailyService daily;
    private CalendarService calendar;

    public RewardsModule(NTHCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public String id() {
        return "rewards";
    }

    @Override
    public void enable() {
        this.daily = new DailyService(plugin);
        this.calendar = new CalendarService(plugin);
        RewardsCommand command = new RewardsCommand(plugin, this);
        plugin.command("daily", command);
        plugin.command("calendrier", command);
        plugin.command("rewards", command);
    }

    @Override
    public void disable() {
        this.daily = null;
        this.calendar = null;
    }

    @Override
    public void reload() {
        if (calendar != null) {
            calendar.reload();
        }
    }

    public DailyService daily() {
        return daily;
    }

    public CalendarService calendar() {
        return calendar;
    }

    public void openDaily(Player player) {
        new DailyGui(plugin, this, player).open();
    }

    public void openCalendar(Player player) {
        new CalendarGui(plugin, this, player).open();
    }

    public void openMenu(Player player) {
        new RewardsMenuGui(plugin, this, player).open();
    }

    /** Utilitaire commun : resume lisible d'une recompense en argent / XP / objets. */
    static String describe(long moneyCents, long xp, int itemCount) {
        StringBuilder sb = new StringBuilder();
        if (moneyCents > 0) {
            sb.append("&e").append(Text.money(moneyCents));
        }
        if (xp > 0) {
            if (!sb.isEmpty()) {
                sb.append("&7, ");
            }
            sb.append("&b").append(xp).append(" XP");
        }
        if (itemCount > 0) {
            if (!sb.isEmpty()) {
                sb.append("&7, ");
            }
            sb.append("&f").append(itemCount).append(" objet(s)");
        }
        return sb.isEmpty() ? "&7rien" : sb.toString();
    }

    static void feedback(Player player) {
        Fx.success(player);
        Fx.title(player, "&6&lRécompense", "&eBien joué !", 10, 40, 10);
    }

    static void giveItems(Player player, java.util.List<org.bukkit.inventory.ItemStack> items) {
        Items.give(player, items);
    }
}
