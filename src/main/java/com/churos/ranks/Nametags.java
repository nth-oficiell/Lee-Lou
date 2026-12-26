package com.churos.ranks;

import com.churos.ChurosSMP;
import com.churos.core.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Ligne d'argent en dessous du pseudo en jeu. Depuis Minecraft 1.21.5, un
 * prefixe d'equipe avec retour a la ligne n'est plus rendu sur deux lignes :
 * chaque joueur porte donc un TextDisplay passager, toujours tourne vers le
 * spectateur (billboard vertical).
 *
 * Geometrie (Minecraft 1.21.11) : le passager est ancre au sommet du joueur
 * (1.8 bloc) et le texte du TextDisplay s'etend vers le haut depuis son
 * origine. Le pseudo vanilla occupe environ 2.075 a 2.325 blocs. Avec une
 * translation de 0.05 et une echelle de 0.8, la ligne d'argent occupe environ
 * 1.85 a 2.05 blocs : juste au-dessus de la tete et sous le pseudo.
 */
public final class Nametags implements Listener {

    private static final double DEFAULT_HEIGHT = 0.05D;
    private static final double DEFAULT_SCALE = 0.8D;

    private final ChurosSMP plugin;
    private final Map<UUID, TextDisplay> displays = new HashMap<>();

    public Nametags(ChurosSMP plugin) {
        this.plugin = plugin;
    }

    public boolean enabled() {
        return plugin.cfg().main().bool("nametag.enabled", true);
    }

    public void refreshAll() {
        if (!enabled()) {
            if (!displays.isEmpty()) {
                removeAll();
            }
            return;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            refresh(player);
        }
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            updateVisibility(viewer);
        }
    }

    public void refresh(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        if (!enabled()) {
            remove(player.getUniqueId());
            return;
        }
        TextDisplay display = displays.get(player.getUniqueId());
        if (display == null || !display.isValid()) {
            display = create(player);
            displays.put(player.getUniqueId(), display);
        }
        float height = height();
        float scale = scale();
        String format = plugin.cfg().main().str("nametag.format", "&a{money}");
        Component text = LegacyComponentSerializer.legacySection().deserialize(Text.color(line(format, player)));
        if (!text.equals(display.text())) {
            display.text(text);
        }
        Transformation transform = display.getTransformation();
        if (Math.abs(transform.getTranslation().y - height) > 0.001F
                || Math.abs(transform.getScale().x - scale) > 0.001F) {
            display.setTransformation(new Transformation(new Vector3f(0F, height, 0F),
                    new Quaternionf(), new Vector3f(scale, scale, scale), new Quaternionf()));
        }
        if (display.getWorld() != player.getWorld()) {
            display.teleport(player.getLocation());
        }
        if (!player.getPassengers().contains(display)) {
            if (display.getVehicle() != null) {
                display.getVehicle().removePassenger(display);
            }
            player.addPassenger(display);
        }
    }

    private TextDisplay create(Player player) {
        float height = height();
        float scale = scale();
        TextDisplay display = player.getWorld().spawn(player.getLocation(), TextDisplay.class, entity -> {
            entity.setPersistent(false);
            entity.setGravity(false);
            entity.setInvulnerable(true);
            entity.setSilent(true);
            entity.setBillboard(Display.Billboard.VERTICAL);
            entity.setAlignment(TextDisplay.TextAlignment.CENTER);
            entity.setLineWidth(300);
            entity.setShadowed(true);
            entity.setSeeThrough(false);
            entity.setDefaultBackground(true);
            entity.setTransformation(new Transformation(new Vector3f(0F, height, 0F),
                    new Quaternionf(), new Vector3f(scale, scale, scale), new Quaternionf()));
        });
        return display;
    }

    /** Affiche la ligne de chaque joueur visible, la masque aux autres (vanish). */
    private void updateVisibility(Player viewer) {
        for (Map.Entry<UUID, TextDisplay> entry : displays.entrySet()) {
            TextDisplay display = entry.getValue();
            if (display == null || !display.isValid()) {
                continue;
            }
            Player target = Bukkit.getPlayer(entry.getKey());
            boolean visible = target != null && viewer.canSee(target);
            if (visible) {
                if (!viewer.canSee(display)) {
                    viewer.showEntity(plugin, display);
                }
            } else if (viewer.canSee(display)) {
                viewer.hideEntity(plugin, display);
            }
        }
    }

    private float height() {
        double value = plugin.cfg().main().dec("nametag.height", DEFAULT_HEIGHT);
        return (float) Math.max(-1.0D, Math.min(5.0D, value));
    }

    private float scale() {
        double value = plugin.cfg().main().dec("nametag.scale", DEFAULT_SCALE);
        return (float) Math.max(0.25D, Math.min(2.0D, value));
    }

    private String line(String format, Player target) {
        String text = format == null ? "&a{money}" : format;
        UUID id = target.getUniqueId();
        if (text.contains("{money}")) {
            text = text.replace("{money}", Text.money(plugin.economy().balance(id)));
        }
        if (text.contains("{bank}")) {
            text = text.replace("{bank}", Text.money(plugin.economy().bank(id)));
        }
        if (text.contains("{total}")) {
            text = text.replace("{total}", Text.money(plugin.economy().balance(id) + plugin.economy().bank(id)));
        }
        if (text.contains("{player}")) {
            text = text.replace("{player}", target.getName());
        }
        return text;
    }

    public void resetAll() {
        removeAll();
    }

    private void removeAll() {
        for (TextDisplay display : displays.values()) {
            destroy(display);
        }
        displays.clear();
    }

    private void remove(UUID uuid) {
        destroy(displays.remove(uuid));
    }

    private void destroy(TextDisplay display) {
        if (display == null) {
            return;
        }
        try {
            if (display.getVehicle() != null) {
                display.getVehicle().removePassenger(display);
            }
        } catch (RuntimeException ignored) {
            // Entite deja retiree.
        }
        try {
            if (display.isValid()) {
                display.remove();
            }
        } catch (RuntimeException ignored) {
            // Entite deja retiree.
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        plugin.getServer().getScheduler().runTaskLater(plugin, this::refreshAll, 1L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        remove(event.getPlayer().getUniqueId());
    }
}
