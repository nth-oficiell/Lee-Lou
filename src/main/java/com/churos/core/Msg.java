package com.churos.core;

import com.churos.ChurosSMP;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Messages centralises dans messages.yml, avec prefixe et placeholders {cle}. */
public final class Msg {

    private final ChurosSMP plugin;
    private FileConfiguration yaml;
    private FileConfiguration defaults;

    public Msg(ChurosSMP plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        this.yaml = plugin.cfg().messages().raw();
        this.defaults = bundled();
    }

    /**
     * Copie des messages livree dans le JAR : les cles ajoutees par une mise a
     * jour restent disponibles meme si le messages.yml du serveur est ancien.
     */
    private FileConfiguration bundled() {
        try (InputStream stream = plugin.getResource("messages.yml")) {
            if (stream == null) {
                return null;
            }
            return YamlConfiguration.loadConfiguration(
                    new InputStreamReader(stream, StandardCharsets.UTF_8));
        } catch (IOException e) {
            plugin.getLogger().warning("Impossible de lire les messages embarques : " + e.getMessage());
            return null;
        }
    }

    public String prefix() {
        return Text.color(yaml.getString("prefix", "&8[&b&lChuros&f&8] &7"));
    }

    public String raw(String key) {
        String value = yaml.getString(key);
        if (value == null && defaults != null) {
            value = defaults.getString(key);
        }
        if (value == null) {
            return "&cMessage manquant : &f" + key;
        }
        return Text.color(value);
    }

    public String text(String key, Object... placeholders) {
        return apply(raw(key), placeholders);
    }

    public java.util.List<String> list(String key, Object... placeholders) {
        List<String> lines = yaml.getStringList(key);
        if (lines.isEmpty() && !yaml.contains(key) && defaults != null) {
            lines = defaults.getStringList(key);
        }
        List<String> out = new ArrayList<>(lines.size());
        for (String line : lines) {
            out.add(apply(Text.color(line), placeholders));
        }
        return out;
    }

    public void send(CommandSender to, String key, Object... placeholders) {
        if (to == null) {
            return;
        }
        String value = apply(raw(key), placeholders);
        if (value.isEmpty()) {
            return;
        }
        to.sendMessage(prefix() + value);
    }

    public void sendRaw(CommandSender to, String value) {
        if (to != null) {
            to.sendMessage(Text.color(value));
        }
    }

    public void broadcast(String key, Object... placeholders) {
        String value = prefix() + apply(raw(key), placeholders);
        plugin.getServer().broadcastMessage(value);
    }

    public void actionBar(Player player, String key, Object... placeholders) {
        if (player == null) {
            return;
        }
        if (!plugin.prefs().enabled(player.getUniqueId(), "actionbar", true)) {
            return;
        }
        player.spigot().sendMessage(ChatMessageType.ACTION_BAR,
                TextComponent.fromLegacyText(prefix() + apply(raw(key), placeholders)));
    }

    public static String apply(String input, Object... placeholders) {
        if (input == null || placeholders == null) {
            return input == null ? "" : input;
        }
        String out = input;
        for (int i = 0; i + 1 < placeholders.length; i += 2) {
            String key = String.valueOf(placeholders[i]);
            String value = placeholders[i + 1] == null ? "" : String.valueOf(placeholders[i + 1]);
            out = out.replace("{" + key + "}", value);
        }
        return out;
    }
}
