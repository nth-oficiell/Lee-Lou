package com.nthcore.bedwars;

import org.bukkit.ChatColor;
import org.bukkit.Color;
import org.bukkit.Material;

import java.util.Locale;

/** Les quatre equipes de BedWars, avec leur couleur et leur laine. */
public enum TeamColor {

    RED("&cRouge", ChatColor.RED, Material.RED_WOOL, Color.fromRGB(220, 50, 50)),
    BLUE("&9Bleu", ChatColor.BLUE, Material.BLUE_WOOL, Color.fromRGB(50, 80, 220)),
    GREEN("&aVert", ChatColor.GREEN, Material.GREEN_WOOL, Color.fromRGB(50, 180, 80)),
    YELLOW("&eJaune", ChatColor.YELLOW, Material.YELLOW_WOOL, Color.fromRGB(230, 200, 50));

    private final String display;
    private final ChatColor color;
    private final Material wool;
    private final Color leather;

    TeamColor(String display, ChatColor color, Material wool, Color leather) {
        this.display = display;
        this.color = color;
        this.wool = wool;
        this.leather = leather;
    }

    public String display() {
        return display;
    }

    public ChatColor color() {
        return color;
    }

    public Material wool() {
        return wool;
    }

    public Color leather() {
        return leather;
    }

    public String colored() {
        return color + ChatColor.stripColor(ChatColor.translateAlternateColorCodes('&', display));
    }

    public static TeamColor parse(String input) {
        if (input == null) {
            return null;
        }
        try {
            return valueOf(input.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
