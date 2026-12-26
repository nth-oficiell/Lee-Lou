package com.churos.core;

import com.churos.ChurosSMP;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

/** Effets sonores et visuels communs a toutes les interfaces. */
public final class Fx {

    private static final String[] KEYS = {"click", "error", "success"};
    private static final String[] KINDS = {"Clic", "Erreur", "Succes"};
    private static final Sound[][] OPTIONS = {
            {Sound.UI_BUTTON_CLICK, Sound.ITEM_BOOK_PAGE_TURN, Sound.BLOCK_NOTE_BLOCK_PLING, Sound.BLOCK_CHEST_OPEN},
            {Sound.ENTITY_VILLAGER_NO, Sound.BLOCK_CHEST_CLOSE, Sound.BLOCK_BELL_USE, Sound.ENTITY_ENDER_DRAGON_GROWL},
            {Sound.ENTITY_PLAYER_LEVELUP, Sound.ENTITY_EXPERIENCE_ORB_PICKUP,
                    Sound.UI_TOAST_CHALLENGE_COMPLETE, Sound.BLOCK_BELL_USE}
    };
    private static final String[][] LABELS = {
            {"Clic de bouton", "Page de livre", "Note claire", "Ouverture de coffre"},
            {"Villageois non", "Coffre ferme", "Cloche", "Dragon"},
            {"Niveau superieur", "Orbe d'XP", "Toast de defi", "Cloche"}
    };

    private Fx() {
    }

    private static boolean sounds(Player player) {
        return player != null && ChurosSMP.get().prefs().enabled(player.getUniqueId(), "sounds", true);
    }

    public static void play(Player player, Sound sound, float volume, float pitch) {
        if (!sounds(player)) {
            return;
        }
        player.playSound(player.getLocation(), sound, volume, pitch);
    }

    // ------------------------------------------------- sons personnalisables

    public static int kindCount() {
        return OPTIONS.length;
    }

    public static String kindKey(int kind) {
        return KEYS[kind];
    }

    public static String kindLabel(int kind) {
        return KINDS[kind];
    }

    public static int optionCount(int kind) {
        return OPTIONS[kind].length;
    }

    public static String optionLabel(int kind, int option) {
        return LABELS[kind][Math.floorMod(option, OPTIONS[kind].length)];
    }

    public static Sound option(int kind, int index) {
        return OPTIONS[kind][Math.floorMod(index, OPTIONS[kind].length)];
    }

    public static int selectedIndex(Player player, int kind) {
        if (player == null) {
            return 0;
        }
        try {
            int value = Integer.parseInt(ChurosSMP.get().prefs()
                    .get(player.getUniqueId(), "gui-sound." + KEYS[kind], "0"));
            return Math.floorMod(value, OPTIONS[kind].length);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public static void select(Player player, int kind, int index) {
        if (player == null) {
            return;
        }
        ChurosSMP.get().prefs().set(player.getUniqueId(), "gui-sound." + KEYS[kind],
                String.valueOf(Math.floorMod(index, OPTIONS[kind].length)));
    }

    public static Sound selectedSound(Player player, int kind) {
        return option(kind, selectedIndex(player, kind));
    }

    public static void click(Player player) {
        play(player, selectedSound(player, 0), 0.5f, 1.4f);
    }

    public static void open(Player player) {
        play(player, Sound.BLOCK_CHEST_OPEN, 0.5f, 1.2f);
    }

    public static void close(Player player) {
        play(player, Sound.BLOCK_CHEST_CLOSE, 0.4f, 1.2f);
    }

    public static void success(Player player) {
        play(player, selectedSound(player, 2), 0.5f, 1.6f);
    }

    public static void error(Player player) {
        play(player, selectedSound(player, 1), 0.6f, 1.0f);
    }

    public static void money(Player player) {
        play(player, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.6f, 1.2f);
    }

    public static void page(Player player) {
        play(player, Sound.ITEM_BOOK_PAGE_TURN, 0.6f, 1.2f);
    }

    public static void actionBar(Player player, String message) {
        if (player == null || !ChurosSMP.get().prefs().enabled(player.getUniqueId(), "actionbar", true)) {
            return;
        }
        player.spigot().sendMessage(ChatMessageType.ACTION_BAR, TextComponent.fromLegacyText(Text.color(message)));
    }

    public static void title(Player player, String title, String subtitle, int fadeIn, int stay, int fadeOut) {
        if (player == null || !ChurosSMP.get().prefs().enabled(player.getUniqueId(), "titles", true)) {
            return;
        }
        player.sendTitle(Text.color(title), Text.color(subtitle), fadeIn, stay, fadeOut);
    }
}
