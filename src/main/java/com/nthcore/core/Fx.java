package com.nthcore.core;

import com.nthcore.NTHCore;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

/** Effets sonores et visuels communs a toutes les interfaces. */
public final class Fx {

    private Fx() {
    }

    private static boolean sounds(Player player) {
        return player != null && NTHCore.get().prefs().enabled(player.getUniqueId(), "sounds", true);
    }

    public static void play(Player player, Sound sound, float volume, float pitch) {
        if (!sounds(player)) {
            return;
        }
        player.playSound(player.getLocation(), sound, volume, pitch);
    }

    public static void click(Player player) {
        play(player, Sound.UI_BUTTON_CLICK, 0.5f, 1.4f);
    }

    public static void open(Player player) {
        play(player, Sound.BLOCK_CHEST_OPEN, 0.5f, 1.2f);
    }

    public static void close(Player player) {
        play(player, Sound.BLOCK_CHEST_CLOSE, 0.4f, 1.2f);
    }

    public static void success(Player player) {
        play(player, Sound.ENTITY_PLAYER_LEVELUP, 0.5f, 1.6f);
    }

    public static void error(Player player) {
        play(player, Sound.ENTITY_VILLAGER_NO, 0.6f, 1.0f);
    }

    public static void money(Player player) {
        play(player, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.6f, 1.2f);
    }

    public static void page(Player player) {
        play(player, Sound.ITEM_BOOK_PAGE_TURN, 0.6f, 1.2f);
    }

    public static void actionBar(Player player, String message) {
        if (player == null || !NTHCore.get().prefs().enabled(player.getUniqueId(), "actionbar", true)) {
            return;
        }
        player.spigot().sendMessage(ChatMessageType.ACTION_BAR, TextComponent.fromLegacyText(Text.color(message)));
    }

    public static void title(Player player, String title, String subtitle, int fadeIn, int stay, int fadeOut) {
        if (player == null || !NTHCore.get().prefs().enabled(player.getUniqueId(), "titles", true)) {
            return;
        }
        player.sendTitle(Text.color(title), Text.color(subtitle), fadeIn, stay, fadeOut);
    }
}
