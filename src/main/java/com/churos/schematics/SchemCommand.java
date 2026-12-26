package com.churos.schematics;

import com.churos.ChurosSMP;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** /schem : gestion et collage des schematiques du dossier du plugin. */
public final class SchemCommand implements CommandExecutor, TabCompleter {

    private static final String PERM_PASTE = "churos.schem.paste";
    private static final String PERM_SAVE = "churos.schem.save";
    private static final String PERM_ADMIN = "churos.schem.admin";
    private static final List<String> SUBCOMMANDS = List.of(
            "list", "paste", "save", "pos1", "pos2", "delete", "help");

    private final ChurosSMP plugin;
    private final SchematicsModule module;

    public SchemCommand(ChurosSMP plugin, SchematicsModule module) {
        this.plugin = plugin;
        this.module = module;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "list" : args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "list" -> list(sender);
            case "help" -> help(sender);
            case "paste" -> paste(sender, args);
            case "save" -> save(sender, args);
            case "pos1" -> position(sender, 0);
            case "pos2" -> position(sender, 1);
            case "delete" -> delete(sender, args);
            default -> help(sender);
        }
        return true;
    }

    // ------------------------------------------------------------------- list

    private void list(CommandSender sender) {
        if (!sender.hasPermission(PERM_PASTE)) {
            plugin.msg().send(sender, "general.no-permission");
            return;
        }
        List<File> files = module.files();
        plugin.msg().send(sender, "schem.list.header");
        if (files.isEmpty()) {
            plugin.msg().send(sender, "schem.list.empty", "folder", module.folder().getPath());
            return;
        }
        for (File file : files) {
            String name = file.getName().substring(0, file.getName().length() - ".schem".length());
            plugin.msg().send(sender, "schem.list.entry", "name", name, "size", size(file));
        }
        plugin.msg().send(sender, "schem.list.total", "count", files.size());
    }

    private String size(File file) {
        long bytes = file.length();
        if (bytes < 1024L) {
            return bytes + " o";
        }
        double kilo = bytes / 1024D;
        if (kilo < 1024D) {
            return String.format(Locale.FRANCE, "%.1f Ko", kilo);
        }
        return String.format(Locale.FRANCE, "%.1f Mo", kilo / 1024D);
    }

    private void help(CommandSender sender) {
        for (String line : plugin.msg().list("schem.help")) {
            plugin.msg().sendRaw(sender, line);
        }
    }

    // ------------------------------------------------------------------ paste

    private void paste(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.msg().send(sender, "general.players-only");
            return;
        }
        if (!player.hasPermission(PERM_PASTE)) {
            plugin.msg().send(player, "general.no-permission");
            return;
        }
        if (args.length < 2) {
            usage(player, "/schem paste <nom> [-a]");
            return;
        }
        String name = args[1];
        File file = module.resolve(name);
        if (file == null) {
            plugin.msg().send(player, "schem.paste.unknown", "name", name);
            return;
        }
        if (module.paster().isRunning()) {
            plugin.msg().send(player, "schem.paste.busy");
            return;
        }
        long maxBytes = Math.max(1, plugin.cfg().main().integer("schematics.max-file-mb", 64))
                * 1024L * 1024L;
        if (file.length() > maxBytes) {
            plugin.msg().send(player, "schem.paste.invalid");
            return;
        }
        boolean includeAir = includeAir(args);
        long maxBlocks = plugin.cfg().main().lng("schematics.max-blocks", 500_000L);

        plugin.async(() -> {
            try {
                Schematic schematic = SchematicIO.read(file, maxBlocks);
                plugin.sync(() -> {
                    if (!player.isOnline()) {
                        return;
                    }
                    if (!module.paster().start(player, name, schematic, includeAir)) {
                        plugin.msg().send(player, "schem.paste.busy");
                    }
                });
            } catch (SchematicIO.TooBigException e) {
                plugin.sync(() -> plugin.msg().send(player, "schem.paste.too-big",
                        "blocks", e.blocks(), "max", e.max()));
            } catch (IOException | RuntimeException e) {
                plugin.sync(() -> plugin.msg().send(player, "schem.paste.invalid"));
            }
        });
    }

    private boolean includeAir(String[] args) {
        boolean flag = plugin.cfg().main().bool("schematics.paste-air", false);
        for (int i = 2; i < args.length; i++) {
            if (args[i].equalsIgnoreCase("-a") || args[i].equalsIgnoreCase("--air")) {
                flag = true;
            }
        }
        return flag;
    }

    // ------------------------------------------------------------------- save

    private void save(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.msg().send(sender, "general.players-only");
            return;
        }
        if (!player.hasPermission(PERM_SAVE)) {
            plugin.msg().send(player, "general.no-permission");
            return;
        }
        if (args.length < 2) {
            usage(player, "/schem save <nom>");
            return;
        }
        String name = args[1];
        if (!module.validName(name)) {
            plugin.msg().send(player, "schem.save.invalid-name");
            return;
        }
        Location[] selection = module.selection(player.getUniqueId());
        if (selection == null || selection[0] == null || selection[1] == null) {
            plugin.msg().send(player, "schem.save.need-pos");
            return;
        }
        if (module.saver().isRunning()) {
            plugin.msg().sendRaw(player, plugin.msg().prefix()
                    + "&cUne sauvegarde est deja en cours, patiente un instant.");
            return;
        }
        module.saver().start(player, name, selection[0], selection[1], module.target(name));
    }

    private void position(CommandSender sender, int point) {
        if (!(sender instanceof Player player)) {
            plugin.msg().send(sender, "general.players-only");
            return;
        }
        if (!player.hasPermission(PERM_SAVE)) {
            plugin.msg().send(player, "general.no-permission");
            return;
        }
        Location location = player.getLocation();
        module.setSelection(player.getUniqueId(), point, location);
        plugin.msg().send(player, "schem.save.pos",
                "point", point + 1,
                "x", location.getBlockX(),
                "y", location.getBlockY(),
                "z", location.getBlockZ());
    }

    // ----------------------------------------------------------------- delete

    private void delete(CommandSender sender, String[] args) {
        if (!sender.hasPermission(PERM_ADMIN)) {
            plugin.msg().send(sender, "general.no-permission");
            return;
        }
        if (args.length < 2) {
            usage(sender, "/schem delete <nom>");
            return;
        }
        String name = args[1];
        File file = module.resolve(name);
        if (file == null) {
            plugin.msg().send(sender, "schem.delete.unknown", "name", name);
            return;
        }
        try {
            Files.deleteIfExists(file.toPath());
            plugin.msg().send(sender, "schem.delete.done", "name", name);
        } catch (IOException e) {
            plugin.msg().sendRaw(sender, plugin.msg().prefix()
                    + "&cSuppression impossible : &f" + e.getMessage());
        }
    }

    private void usage(CommandSender sender, String usage) {
        plugin.msg().send(sender, "general.usage", "usage", usage);
    }

    // -------------------------------------------------------------- completion

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length <= 1) {
            String prefix = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
            return SUBCOMMANDS.stream().filter(sub -> sub.startsWith(prefix)).toList();
        }
        if (args.length == 2) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            if (sub.equals("paste") || sub.equals("delete")) {
                String prefix = args[1].toLowerCase(Locale.ROOT);
                List<String> names = new ArrayList<>();
                for (File file : module.files()) {
                    String name = file.getName().substring(0, file.getName().length() - ".schem".length());
                    if (name.toLowerCase(Locale.ROOT).startsWith(prefix)) {
                        names.add(name);
                    }
                }
                return names;
            }
        }
        return List.of();
    }
}
