package com.churos.schematics;

import com.churos.ChurosSMP;
import com.churos.core.Module;
import org.bukkit.Location;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Module schematiques : cree le dossier au demarrage et expose la commande
 * /schem (liste, collage, sauvegarde d'une zone, suppression).
 */
public final class SchematicsModule implements Module {

    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_-]{1,32}");

    private final ChurosSMP plugin;
    private final Map<UUID, Location[]> selections = new HashMap<>();
    private File folder;
    private SchematicPaster paster;
    private SchematicSaver saver;

    public SchematicsModule(ChurosSMP plugin) {
        this.plugin = plugin;
    }

    @Override
    public String id() {
        return "schematics";
    }

    @Override
    public void enable() {
        this.folder = new File(plugin.getDataFolder(), "schematics");
        if (!folder.exists() && !folder.mkdirs()) {
            plugin.getLogger().warning("Impossible de creer le dossier des schematiques : " + folder);
        }
        this.paster = new SchematicPaster(plugin);
        this.saver = new SchematicSaver(plugin);
        plugin.command("schem", new SchemCommand(plugin, this));
        plugin.getLogger().info("Schematiques : " + folder.getAbsolutePath()
                + " (" + files().size() + " fichier(s)).");
    }

    @Override
    public void disable() {
        if (paster != null) {
            paster.cancel();
        }
        if (saver != null) {
            saver.cancel();
        }
    }

    @Override
    public String status() {
        return files().size() + " schematique(s)";
    }

    public File folder() {
        return folder;
    }

    public SchematicPaster paster() {
        return paster;
    }

    public SchematicSaver saver() {
        return saver;
    }

    /** Fichiers .schem du dossier, tries par nom. */
    public List<File> files() {
        if (folder == null || !folder.isDirectory()) {
            return List.of();
        }
        File[] found = folder.listFiles((dir, name) -> name.toLowerCase().endsWith(".schem"));
        if (found == null) {
            return List.of();
        }
        List<File> list = new ArrayList<>(List.of(found));
        list.sort(Comparator.comparing(File::getName, String.CASE_INSENSITIVE_ORDER));
        return list;
    }

    /** Resout un nom sur un fichier du dossier, sans autoriser de traversee. */
    public File resolve(String name) {
        if (name == null || !NAME.matcher(name).matches()) {
            return null;
        }
        if (folder == null) {
            return null;
        }
        File file = new File(folder, name + ".schem");
        try {
            if (!file.getCanonicalPath().startsWith(folder.getCanonicalPath() + File.separator)) {
                return null;
            }
        } catch (IOException e) {
            return null;
        }
        return file.isFile() ? file : null;
    }

    public File target(String name) {
        return new File(folder, name + ".schem");
    }

    public boolean validName(String name) {
        return name != null && NAME.matcher(name).matches();
    }

    public Location[] selection(UUID player) {
        return selections.get(player);
    }

    public void setSelection(UUID player, int point, Location location) {
        Location[] current = selections.computeIfAbsent(player, key -> new Location[2]);
        current[Math.max(0, Math.min(1, point))] = location.clone();
    }

    public void clearSelection(UUID player) {
        selections.remove(player);
    }
}
