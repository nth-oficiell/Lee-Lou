package com.nthcore.anticheat;

import com.nthcore.NTHCore;
import com.nthcore.core.Module;
import net.kyori.adventure.text.Component;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDamageEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityResurrectEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerToggleFlightEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Matrix, l'anti-triche de Matrix SMP, inspire des principes de GrimAC :
 * prediction du mouvement (gravite, vitesse), portee geometrique calculee sur
 * la hitbox de la cible avec compensation de latence, viseur et murs, recul,
 * clics, minage selon l'outil, scaffold, cadence et paquets invalides.
 *
 * <p>L'API Bukkit ne donne pas acces aux paquets du client : Matrix reste un
 * anti-triche par evenements, sans simulation packet-level complete. Fly,
 * Speed, BadPackets et les attaques invalides provoquent un setback ou une
 * annulation ; les autres detections alertent le staff et sont tracees dans la
 * console. Un kick automatique optionnel existe (anticheat.auto-kick). La
 * permission nthcore.ac.bypass n'est accordee a personne par defaut.</p>
 */
public final class AntiCheatModule implements Module, Listener {

    private static final long GRACE_MILLIS = 3000L;
    private static final long FLAG_THROTTLE_MILLIS = 250L;

    private final NTHCore plugin;
    private final Map<UUID, PlayerData> players = new HashMap<>();
    private final Map<UUID, java.util.Deque<Long>> killTimes = new HashMap<>();

    public AntiCheatModule(NTHCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public String id() {
        return "anticheat";
    }

    @Override
    public void enable() {
        plugin.command("ac", new AcCommand(plugin, this));
        plugin.command("sus", new SusCommand(plugin, this));
        if (!enabled()) {
            return;
        }
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        plugin.timer(this::decay, 100L, 100L);
    }

    @Override
    public void disable() {
        players.clear();
    }

    @Override
    public String status() {
        if (!enabled()) {
            return "desactive (verifications coupees)";
        }
        return players.size() + " joueur(s) suivi(s), " + flagged() + " signale(s)";
    }

    public NTHCore plugin() {
        return plugin;
    }

    public boolean enabled() {
        return cfgBool("behavior-enabled", true);
    }

    public int checkCount() {
        return enabled() ? CheckType.values().length : 0;
    }

    public int flagged() {
        int count = 0;
        for (PlayerData data : players.values()) {
            if (data.totalViolations() > 0) {
                count++;
            }
        }
        return count;
    }

    private boolean cfgBool(String path, boolean def) {
        return plugin.cfg().main().bool("anticheat." + path, def);
    }

    private int cfgInt(String path, int def) {
        return plugin.cfg().main().integer("anticheat." + path, def);
    }

    private double cfgDec(String path, double def) {
        return plugin.cfg().main().dec("anticheat." + path, def);
    }

    PlayerData data(Player player) {
        return players.computeIfAbsent(player.getUniqueId(), key -> new PlayerData());
    }

    PlayerData data(UUID uuid) {
        return players.get(uuid);
    }

    PlayerData dataOrCreate(Player player) {
        return data(player);
    }

    private void decay() {
        for (PlayerData data : players.values()) {
            data.decay();
        }
    }

    /** Enregistre une violation et alerte le staff (au plus une fois par delai). */
    void flag(Player player, CheckType type, String info) {
        if (!enabled() || player.hasPermission("nthcore.ac.bypass")) {
            return;
        }
        PlayerData data = data(player);
        long now = System.currentTimeMillis();
        if (now - data.lastFlagAt(type) < FLAG_THROTTLE_MILLIS) {
            return;
        }
        data.lastFlagAt(type, now);
        data.increment(type);
        data.lastInfo(type, info);
        data.logFlag(type, info);
        int total = data.totalViolations();
        int kickAfter = Math.max(5, cfgInt("kick-after", 40));
        if (cfgBool("auto-kick", false) && total >= kickAfter && !data.punished()) {
            data.punished(true);
            player.kick(Component.text("Anti-triche Matrix : trop de violations (" + total + ")"));
            return;
        }
        if (!cfgBool("alerts", true) || !data.alerts()) {
            return;
        }
        long cooldown = Math.max(1, cfgInt("alert-cooldown-seconds", 5)) * 1000L;
        if (now - data.lastAlert(type) < cooldown) {
            return;
        }
        data.alertAt(type, now);
        // Toujours tracer dans la console : un staff seul en jeu voit le cheat.
        plugin.getLogger().warning("[Matrix] " + player.getName() + " (" + player.getPing()
                + "ms) » " + type.display() + " (" + info + ") total=" + total);
        String message = plugin.msg().prefix() + "&c[Matrix] &f" + player.getName()
                + " &8(&7" + player.getPing() + "ms&8) &7» &c" + type.display()
                + " &8(" + info + ")";
        for (Player staff : plugin.getServer().getOnlinePlayers()) {
            if (!staff.hasPermission("nthcore.ac.alerts")) {
                continue;
            }
            // Un admin qui teste doit voir ses propres alertes.
            if (staff.equals(player) && !player.hasPermission("nthcore.ac.admin")) {
                continue;
            }
            staff.sendMessage(message);
        }
    }

    private boolean grace(Player player, PlayerData data) {
        return System.currentTimeMillis() < data.graceUntil();
    }

    private boolean exemptMovement(Player player) {
        GameMode mode = player.getGameMode();
        return player.getAllowFlight() || mode == GameMode.CREATIVE || mode == GameMode.SPECTATOR
                || player.isGliding() || player.isInsideVehicle() || player.isDead()
                || player.hasPotionEffect(PotionEffectType.SLOW_FALLING)
                || player.hasPotionEffect(PotionEffectType.LEVITATION);
    }

    private boolean inLiquidOrClimbable(Player player) {
        Material feet = player.getLocation().getBlock().getType();
        Material below = player.getLocation().clone().subtract(0D, 0.2D, 0D).getBlock().getType();
        return feet == Material.WATER || feet == Material.LAVA || below == Material.WATER
                || feet == Material.COBWEB || below == Material.COBWEB
                || feet == Material.POWDER_SNOW || below == Material.POWDER_SNOW
                || Tag.CLIMBABLE.isTagged(feet) || Tag.CLIMBABLE.isTagged(below);
    }

    /**
     * Bloc sur lequel on peut reellement se tenir, d'apres sa forme de
     * collision serveur (plaques, rails, tapis comptent ; air, eau, panneaux non).
     */
    private boolean standable(Block block) {
        Material type = block.getType();
        if (type.isAir() || type == Material.WATER || type == Material.LAVA) {
            return false;
        }
        if (type.isSolid() || type == Material.SCAFFOLDING || type == Material.LILY_PAD) {
            return true;
        }
        return !block.getCollisionShape().getBoundingBoxes().isEmpty();
    }

    /**
     * Sol verifie cote serveur : ne depend pas du onGround envoye par le
     * client. La plage couvre aussi les barrieres et murets (1,5 bloc).
     */
    private boolean solidGround(Location location) {
        for (double depth = 0.05D; depth <= 1.55D; depth += 0.3D) {
            if (standable(location.clone().subtract(0D, depth, 0D).getBlock())) {
                return true;
            }
        }
        return false;
    }

    /** Un support existe-t-il dans la colonne sous les pieds ? */
    private boolean hasSupportNear(Location location, int depth) {
        for (int step = 1; step <= depth; step++) {
            if (standable(location.clone().subtract(0D, step, 0D).getBlock())) {
                return true;
            }
        }
        return false;
    }

    private boolean onSlippery(Player player) {
        Material below = player.getLocation().clone().subtract(0D, 0.3D, 0D).getBlock().getType();
        return below == Material.ICE || below == Material.PACKED_ICE
                || below == Material.BLUE_ICE || below == Material.FROSTED_ICE
                || below == Material.SLIME_BLOCK;
    }

    /** Bloc qui renvoie ou absorbe une chute (slime, lit) : la gravite change. */
    private boolean onBounceBlock(Player player) {
        Location location = player.getLocation();
        for (int depth = 1; depth <= 3; depth++) {
            Material type = location.clone().subtract(0D, depth, 0D).getBlock().getType();
            if (type == Material.SLIME_BLOCK || type == Material.HONEY_BLOCK || Tag.BEDS.isTagged(type)) {
                return true;
            }
        }
        // Miel sur les cotes : la chute est ralentie sans etre une triche.
        for (int ox = -1; ox <= 1; ox++) {
            for (int oz = -1; oz <= 1; oz++) {
                if (location.clone().add(ox, 0D, oz).getBlock().getType() == Material.HONEY_BLOCK) {
                    return true;
                }
            }
        }
        return false;
    }

    private double speedLimit(Player player) {
        double limit = cfgDec("max-speed-per-tick", 0.42D);
        PotionEffect speed = player.getPotionEffect(PotionEffectType.SPEED);
        if (speed != null) {
            limit *= 1D + 0.2D * (speed.getAmplifier() + 1);
        }
        return Math.max(0.15D, limit);
    }

    private void setback(Player player, PlayerData data, Location location) {
        if (!cfgBool("setback", true)) {
            return;
        }
        Location target = location != null ? location : data.lastGround();
        if (target == null || target.getWorld() == null) {
            return;
        }
        player.teleport(target, PlayerTeleportEvent.TeleportCause.PLUGIN);
        player.setFallDistance(0F);
        data.speedTicks(0);
        data.ascendingTicks(0);
        data.gravityTicks(0);
        data.clearVelocity();
    }

    // ------------------------------------------------------------- mouvement

    @EventHandler
    public void onMove(PlayerMoveEvent event) {
        if (!enabled() || !event.hasChangedPosition()) {
            return;
        }
        Player player = event.getPlayer();
        PlayerData data = data(player);
        Location from = event.getFrom();
        Location to = event.getTo();
        if (to == null) {
            return;
        }

        // BadPackets : position ou rotation impossible envoyee par le client.
        if (!Double.isFinite(to.getX()) || !Double.isFinite(to.getY()) || !Double.isFinite(to.getZ())
                || !Double.isFinite(to.getYaw()) || !Double.isFinite(to.getPitch())
                || Math.abs(to.getPitch()) > 90.01D
                || Math.abs(to.getX()) > 3.0E7D || Math.abs(to.getZ()) > 3.0E7D) {
            flag(player, CheckType.BADPACKETS, "position ou rotation invalide");
            event.setTo(from);
            return;
        }

        long now = System.currentTimeMillis();
        data.recordTrail(to, now);

        double dx = to.getX() - from.getX();
        double dz = to.getZ() - from.getZ();
        double dy = to.getY() - from.getY();
        double horizontal = Math.sqrt(dx * dx + dz * dz);

        boolean ground = solidGround(to);
        if (ground) {
            data.lastGround(to.clone());
            data.ascendingTicks(0);
            data.hoverTicks(0);
            data.airTicks(0);
            data.gravityTicks(0);
            data.fallArmed(false);
        } else {
            data.airTicks(data.airTicks() + 1);
        }
        if (player.getFallDistance() > 3F) {
            data.fallArmed(true);
        }

        // Velocity : apres un recul serveur, le joueur doit bouger dans le sens du recul.
        if (now < data.velocityUntil()) {
            data.addVelocityMove(horizontal);
            if (data.velocityTicks() >= 4) {
                double expected = data.velocityExpected();
                double moved = data.velocityMoved();
                data.clearVelocity();
                if (expected > 0.18D && moved < Math.max(0.06D, expected * 0.25D)) {
                    flag(player, CheckType.VELOCITY,
                            String.format(Locale.ROOT, "recul annule (%.2f/%.2f)", moved, expected));
                }
            }
        } else if (data.velocityExpected() > 0D) {
            data.clearVelocity();
        }

        if (inLiquidOrClimbable(player) || exemptMovement(player) || grace(player, data)) {
            if (inLiquidOrClimbable(player) && ground && !player.isSwimming()
                    && !player.isFlying() && horizontal > 0.08D) {
                flag(player, CheckType.JESUS, "marche sur un liquide");
                setback(player, data, from);
            }
            data.ascendingTicks(0);
            data.speedTicks(0);
            data.gravityTicks(0);
            data.lastDy(dy);
            data.lastLocation(to.clone());
            return;
        }

        // Recul : tolerance d'une seconde apres des degats (knockback legitime).
        if (now < data.knockbackUntil()) {
            data.ascendingTicks(0);
            data.speedTicks(0);
            data.hoverTicks(0);
            data.gravityTicks(0);
            data.lastDy(dy);
            data.lastLocation(to.clone());
            return;
        }

        // BadPackets : saut de position impossible en un seul tick.
        if (horizontal > 8D || dy > 4D) {
            flag(player, CheckType.BADPACKETS,
                    String.format(Locale.ROOT, "deplacement %.1f b/t", Math.max(horizontal, Math.abs(dy))));
            setback(player, data, from);
            return;
        }

        // Fly : en l'air, la vitesse verticale doit diminuer a chaque tick (gravite).
        if (!ground) {
            boolean boost = player.hasPotionEffect(PotionEffectType.SLOW_FALLING)
                    || player.hasPotionEffect(PotionEffectType.LEVITATION)
                    || player.hasPotionEffect(PotionEffectType.JUMP_BOOST)
                    || now < data.windChargeUntil()
                    || onBounceBlock(player);
            if (!boost && data.airTicks() > 1) {
                if (dy > data.lastDy() - 0.025D && dy > -0.4D) {
                    data.gravityTicks(data.gravityTicks() + 1);
                } else {
                    data.gravityTicks(0);
                }
            }
            int gravityLimit = Math.max(2, cfgInt("gravity-ticks", 5));
            if (data.gravityTicks() > gravityLimit) {
                flag(player, CheckType.FLY, String.format(Locale.ROOT, "gravite ignoree dy=%.2f", dy));
                setback(player, data, from);
                data.gravityTicks(0);
                data.airTicks(0);
            }

            // Fly : montee ou vol stationnaire anormal, sans support legitime.
            if (dy >= -0.02D) {
                data.ascendingTicks(data.ascendingTicks() + 1);
            } else {
                data.ascendingTicks(data.ascendingTicks() - 2);
            }
            int flyTicks = Math.max(6, cfgInt("fly-ticks", 10));
            if (!onSlippery(player) && data.ascendingTicks() > flyTicks) {
                flag(player, CheckType.FLY, String.format(Locale.ROOT, "montee dy=%.2f", dy));
                setback(player, data, from);
                data.ascendingTicks(0);
            }
            if (Math.abs(dy) < 0.05D && !hasSupportNear(to, 4)) {
                data.hoverTicks(data.hoverTicks() + 1);
            } else {
                data.hoverTicks(0);
            }
            int hoverTicks = Math.max(8, cfgInt("hover-ticks", 25));
            if (data.hoverTicks() > hoverTicks) {
                flag(player, CheckType.FLY, "vol stationnaire");
                setback(player, data, from);
                data.hoverTicks(0);
            }
        } else {
            // Fly / Step : montee impossible depuis le sol (hors saut, slime, lit, wind charge).
            if (dy > 0.65D && !player.hasPotionEffect(PotionEffectType.JUMP_BOOST)
                    && !onBounceBlock(player) && now >= data.windChargeUntil()) {
                flag(player, CheckType.FLY, String.format(Locale.ROOT, "saut impossible dy=%.2f", dy));
                setback(player, data, from);
            }
            data.ascendingTicks(0);
            data.hoverTicks(0);
        }
        data.lastDy(dy);

        // Speed : distance horizontale trop elevee plusieurs ticks de suite.
        if (!ground || onSlippery(player) || player.isSwimming()) {
            data.speedTicks(0);
        } else if (horizontal > speedLimit(player)) {
            data.speedTicks(data.speedTicks() + 1);
        } else {
            data.speedTicks(data.speedTicks() - 1);
        }
        if (data.speedTicks() >= 5) {
            flag(player, CheckType.SPEED, String.format(Locale.ROOT, "%.2f b/t", horizontal));
            setback(player, data, from);
            data.speedTicks(0);
        } else if (ground && !onSlippery(player) && horizontal > speedLimit(player) * 1.8D) {
            flag(player, CheckType.SPEED, String.format(Locale.ROOT, "%.2f b/t", horizontal));
            setback(player, data, from);
        }

        // Timer : cadence de deplacement superieure a ce que le serveur produit.
        data.recordMove(now);
        int maxMoves = Math.max(25, cfgInt("max-moves-per-5s", 130));
        int moves = data.movesInFiveSeconds(now);
        if (moves > maxMoves) {
            flag(player, CheckType.TIMER, moves + " mouvements/5 s");
            data.clearMoves();
        }
        data.lastLocation(to.clone());
    }

    /** Recul, explosion ou projectile : on laisse une seconde au joueur. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player victim)) {
            return;
        }
        data(victim).knockbackUntil(System.currentTimeMillis() + 1000L);
        if (!enabled()) {
            return;
        }
        EntityDamageEvent.DamageCause cause = event.getCause();
        if (cause == EntityDamageEvent.DamageCause.ENTITY_ATTACK
                || cause == EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK
                || cause == EntityDamageEvent.DamageCause.PROJECTILE
                || cause == EntityDamageEvent.DamageCause.ENTITY_EXPLOSION
                || cause == EntityDamageEvent.DamageCause.BLOCK_EXPLOSION) {
            plugin.later(() -> armVelocity(victim), 1L);
        }
    }

    /** Prepare la verification de recul : le joueur doit etre pousse par le knockback. */
    private void armVelocity(Player victim) {
        if (!enabled() || !cfgBool("velocity-check", true) || !victim.isOnline()
                || victim.isDead() || victim.isInsideVehicle() || victim.isGliding()
                || victim.hasPermission("nthcore.ac.bypass")) {
            return;
        }
        GameMode mode = victim.getGameMode();
        if (mode != GameMode.SURVIVAL && mode != GameMode.ADVENTURE) {
            return;
        }
        long now = System.currentTimeMillis();
        PlayerData data = data(victim);
        if (now < data.velocityUntil() || inLiquidOrClimbable(victim) || grace(victim, data)) {
            return;
        }
        Vector velocity = victim.getVelocity();
        double horizontal = Math.sqrt(velocity.getX() * velocity.getX() + velocity.getZ() * velocity.getZ());
        if (horizontal < 0.18D) {
            return;
        }
        Location location = victim.getLocation();
        Vector direction = new Vector(velocity.getX(), 0D, velocity.getZ()).normalize();
        for (double step : new double[]{0.7D, 1.1D}) {
            Location probe = location.clone().add(direction.getX() * step, 0.1D, direction.getZ() * step);
            if (!probe.getBlock().isPassable()) {
                return;
            }
        }
        data.armVelocity(now + 450L, horizontal);
    }

    // ---------------------------------------------------------------- combat

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onAttack(EntityDamageByEntityEvent event) {
        if (!enabled() || !(event.getDamager() instanceof Player attacker)
                || !(event.getEntity() instanceof Player victim) || attacker.equals(victim)) {
            return;
        }
        if (attacker.getGameMode() != GameMode.SURVIVAL && attacker.getGameMode() != GameMode.ADVENTURE) {
            return;
        }
        // Les degats de balayage touchent des cibles hors du viseur : legitimes.
        if (event.getCause() == EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK) {
            return;
        }
        PlayerData data = data(attacker);
        long now = System.currentTimeMillis();
        data.attack(now);
        data.click(now);
        checkCps(attacker, data);
        data.hit(victim.getUniqueId(), now);

        // Hitbox de la victime replacee a l'instant ou l'attaquant la voyait (latence).
        BoundingBox box = victim.getBoundingBox().clone();
        Location past = data(victim).trailAt(now - Math.min(350L, Math.max(0L, attacker.getPing())));
        if (past != null && victim.getWorld().equals(past.getWorld())) {
            box.shift(past.toVector().subtract(victim.getLocation().toVector()));
        }
        box.expand(0.06D, 0.06D, 0.06D);

        Location eyes = attacker.getEyeLocation();
        Vector eyeVec = eyes.toVector();
        Vector direction = eyes.getDirection();
        if (direction.lengthSquared() > 0D) {
            direction.normalize();
        }
        double distance = distanceToBox(box, eyeVec);
        data.addReach(distance);

        // Reach : distance reelle de l'oeil a la hitbox, tolerance selon le ping.
        double reachLimit = Math.max(1.5D, cfgDec("max-reach", 3.15D)) + 0.05D
                + Math.min(0.3D, Math.max(0, attacker.getPing()) / 1000D * 0.15D);
        int buffer = Math.max(1, cfgInt("reach-buffer", 2));
        if (cfgBool("reach-check", true)) {
            if (distance > reachLimit) {
                data.reachBuffer(data.reachBuffer() + 1);
                if (data.reachBuffer() >= buffer) {
                    flag(attacker, CheckType.REACH, String.format(Locale.ROOT, "%.2f blocs", distance));
                    data.reachBuffer(0);
                }
                if (distance > reachLimit + 0.25D) {
                    event.setCancelled(true);
                }
            } else if (data.reachBuffer() > 0) {
                data.reachBuffer(data.reachBuffer() - 1);
            }
        }

        // Hitbox : la cible doit etre dans le viseur et sans mur entre les deux.
        if (cfgBool("hitbox-check", true)) {
            BoundingBox lookBox = box.clone().expand(0.25D, 0.12D, 0.25D);
            RayTraceResult boxHit = lookBox.rayTrace(eyeVec, direction, 8D);
            if (boxHit == null && distance > 1.4D) {
                data.lookBuffer(data.lookBuffer() + 1);
                if (data.lookBuffer() >= buffer) {
                    flag(attacker, CheckType.HITBOX, "cible hors du viseur");
                    data.lookBuffer(0);
                    event.setCancelled(true);
                }
            } else {
                if (boxHit != null) {
                    double boxDistance = boxHit.getHitPosition().distance(eyeVec);
                    RayTraceResult blockHit = attacker.getWorld().rayTraceBlocks(eyes, direction,
                            Math.max(0.1D, boxDistance - 0.02D), FluidCollisionMode.NEVER, true);
                    if (blockHit != null && blockHit.getHitPosition().distance(eyeVec) < boxDistance - 0.05D
                            && distance > 1.6D) {
                        data.lookBuffer(data.lookBuffer() + 1);
                        if (data.lookBuffer() >= buffer) {
                            flag(attacker, CheckType.HITBOX, "attaque a travers un mur");
                            data.lookBuffer(0);
                            event.setCancelled(true);
                        }
                    } else {
                        data.lookBuffer(0);
                    }
                } else {
                    data.lookBuffer(0);
                }
            }
        }

        // KillAura : plusieurs cibles touchees dans la meme fraction de seconde.
        if (data.distinctTargets() >= 3) {
            flag(attacker, CheckType.KILLAURA, "3 cibles en 400 ms");
            event.setCancelled(true);
        }
    }

    private static double distanceToBox(BoundingBox box, Vector point) {
        double dx = Math.max(Math.max(box.getMinX() - point.getX(), 0D), point.getX() - box.getMaxX());
        double dy = Math.max(Math.max(box.getMinY() - point.getY(), 0D), point.getY() - box.getMaxY());
        double dz = Math.max(Math.max(box.getMinZ() - point.getZ(), 0D), point.getZ() - box.getMaxZ());
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    @EventHandler
    public void onClick(PlayerInteractEvent event) {
        if (!enabled() || event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Action action = event.getAction();
        Player player = event.getPlayer();
        PlayerData data = data(player);
        long now = System.currentTimeMillis();
        if (action == Action.RIGHT_CLICK_AIR || action == Action.RIGHT_CLICK_BLOCK) {
            ItemStack hand = event.getItem();
            if (hand != null && hand.getType() == Material.WIND_CHARGE) {
                data.windChargeUntil(now + 1500L);
            }
            return;
        }
        if (action != Action.LEFT_CLICK_AIR && action != Action.LEFT_CLICK_BLOCK) {
            return;
        }
        // Un clic d'attaque est deja compte dans onAttack : evite le doublon.
        if (now - data.lastAttackAt() < 40L) {
            return;
        }
        data.click(now);
        checkCps(player, data);
    }

    private void checkCps(Player player, PlayerData data) {
        int cps = data.cps();
        int maxCps = Math.max(6, cfgInt("max-cps", 14));
        if (cps < 8) {
            return;
        }
        int samples = data.clickSamples();
        double deviation = data.intervalDeviation();
        boolean tooFast = cps > maxCps;
        boolean robotic = cps >= 11 && samples >= 12 && deviation < 5D;
        if (tooFast || robotic) {
            flag(player, CheckType.AUTOCLICKER,
                    "cps=" + cps + (deviation == Double.MAX_VALUE
                            ? "" : ", ecart=" + String.format(Locale.ROOT, "%.1f", deviation)));
        }
    }

    // ------------------------------------------------------------------ blocs

    @EventHandler
    public void onBlockDamage(BlockDamageEvent event) {
        if (!enabled() || event.getInstaBreak()) {
            return;
        }
        PlayerData data = data(event.getPlayer());
        if (data.breakStartedAt() == 0L || data.breakBlock() == null
                || !data.breakBlock().equals(event.getBlock().getLocation())) {
            data.startBreak(event.getBlock().getType(), event.getBlock().getLocation(),
                    System.currentTimeMillis());
        }
    }

    @EventHandler
    public void onBlockBreak(BlockBreakEvent event) {
        if (!enabled()) {
            return;
        }
        Player player = event.getPlayer();
        PlayerData data = data(player);
        long now = System.currentTimeMillis();
        data.broken();
        data.recordBreak(now);
        long started = data.breakStartedAt();
        Material material = data.breakMaterial();
        Location blockLocation = data.breakBlock();
        if (started > 0L && material == event.getBlock().getType() && blockLocation != null
                && blockLocation.equals(event.getBlock().getLocation())) {
            long elapsed = now - started;
            float hardness = material.getHardness();
            if (hardness > 0.05F && elapsed < 4000L) {
                double expected = minBreakMillis(player, material);
                if (expected > 80D && elapsed < expected * 0.5D) {
                    flag(player, CheckType.FASTBREAK, String.format(Locale.ROOT,
                            "%d ms < %d ms attendus", elapsed, Math.round(expected)));
                }
            }
        }
        data.clearBreak();
        int maxBreaks = Math.max(1, cfgInt("max-blocks-per-second", 12));
        if (data.breaksInSecond() > maxBreaks) {
            flag(player, CheckType.NUKER, data.breaksInSecond() + " blocs/s");
        }
    }

    /**
     * Temps minimal de casse d'un bloc par ce joueur (formule vanilla
     * simplifiee : durete, outil adapte, efficacite, haste, eau, en l'air).
     */
    private double minBreakMillis(Player player, Material material) {
        float hardness = material.getHardness();
        if (hardness <= 0F) {
            return 0D;
        }
        ItemStack tool = player.getInventory().getItemInMainHand();
        double speed = toolSpeed(tool, material);
        boolean correct = isCorrectTool(tool, material);
        if (speed > 1D) {
            int efficiency = tool.getEnchantmentLevel(Enchantment.EFFICIENCY);
            if (efficiency > 0) {
                speed += efficiency * efficiency + 1D;
            }
        }
        PotionEffect haste = player.getPotionEffect(PotionEffectType.HASTE);
        if (haste == null) {
            haste = player.getPotionEffect(PotionEffectType.CONDUIT_POWER);
        }
        if (haste != null) {
            speed *= 1D + 0.2D * (haste.getAmplifier() + 1);
        }
        if (player.isInWater() && tool.getEnchantmentLevel(Enchantment.AQUA_AFFINITY) <= 0) {
            speed /= 5D;
        }
        if (!player.isOnGround()) {
            speed /= 5D;
        }
        double damage = speed / hardness / (correct ? 30D : 100D);
        if (damage <= 0D) {
            return 0D;
        }
        int ticks = (int) Math.ceil(1D / damage);
        return ticks * 50D;
    }

    private double toolSpeed(ItemStack tool, Material material) {
        if (tool == null || tool.getType().isAir()) {
            return 1D;
        }
        Material type = tool.getType();
        String name = type.name();
        double base;
        if (name.startsWith("WOODEN_")) {
            base = 2D;
        } else if (name.startsWith("STONE_")) {
            base = 4D;
        } else if (name.startsWith("IRON_")) {
            base = 6D;
        } else if (name.startsWith("DIAMOND_")) {
            base = 8D;
        } else if (name.startsWith("NETHERITE_")) {
            base = 9D;
        } else if (name.startsWith("GOLDEN_")) {
            base = 12D;
        } else if (type == Material.SHEARS) {
            return Tag.LEAVES.isTagged(material) || Tag.WOOL.isTagged(material) ? 5D : 1D;
        } else {
            return 1D;
        }
        boolean applies;
        if (name.endsWith("_PICKAXE")) {
            applies = Tag.MINEABLE_PICKAXE.isTagged(material);
        } else if (name.endsWith("_AXE")) {
            applies = Tag.MINEABLE_AXE.isTagged(material);
        } else if (name.endsWith("_SHOVEL")) {
            applies = Tag.MINEABLE_SHOVEL.isTagged(material);
        } else if (name.endsWith("_HOE")) {
            applies = Tag.MINEABLE_HOE.isTagged(material);
        } else if (name.endsWith("_SWORD")) {
            applies = material == Material.COBWEB || material == Material.BAMBOO;
        } else {
            applies = false;
        }
        return applies ? base : 1D;
    }

    private boolean isCorrectTool(ItemStack tool, Material material) {
        Material type = tool == null ? Material.AIR : tool.getType();
        String name = type.name();
        if (name.endsWith("_PICKAXE")) {
            return Tag.MINEABLE_PICKAXE.isTagged(material);
        }
        if (name.endsWith("_AXE")) {
            return Tag.MINEABLE_AXE.isTagged(material);
        }
        if (name.endsWith("_SHOVEL")) {
            return Tag.MINEABLE_SHOVEL.isTagged(material);
        }
        if (name.endsWith("_HOE")) {
            return Tag.MINEABLE_HOE.isTagged(material);
        }
        if (name.endsWith("_SWORD")) {
            return material == Material.COBWEB || material == Material.BAMBOO;
        }
        if (type == Material.SHEARS) {
            return Tag.LEAVES.isTagged(material) || Tag.WOOL.isTagged(material);
        }
        // Sans outil : seuls les blocs qui n'exigent pas de pioche restent rapides.
        return !Tag.MINEABLE_PICKAXE.isTagged(material);
    }

    @EventHandler(ignoreCancelled = true)
    public void onToggleFlight(PlayerToggleFlightEvent event) {
        if (!enabled() || !event.isFlying()) {
            return;
        }
        Player player = event.getPlayer();
        if (!player.getAllowFlight() && player.getGameMode() != GameMode.CREATIVE
                && player.getGameMode() != GameMode.SPECTATOR) {
            flag(player, CheckType.FLY, "vol force");
        }
    }

    @EventHandler
    public void onBlockPlace(BlockPlaceEvent event) {
        if (!enabled()) {
            return;
        }
        Player player = event.getPlayer();
        PlayerData data = data(player);
        data.placed();
        data.recordPlace(System.currentTimeMillis());
        Location location = player.getLocation();
        if (event.getBlockPlaced().getY() <= location.getBlockY()
                && location.getPitch() < -55F && data.placesInSecond() > 6) {
            flag(player, CheckType.SCAFFOLD, data.placesInSecond() + " blocs/s sous les pieds");
        }
        if (data.placesInSecond() > 14) {
            flag(player, CheckType.FASTPLACE, data.placesInSecond() + " blocs/s");
        }
    }

    // ------------------------------------------------------------------ divers

    @EventHandler(priority = EventPriority.MONITOR)
    public void onFall(EntityDamageEvent event) {
        if (!enabled() || event.getCause() != EntityDamageEvent.DamageCause.FALL
                || !(event.getEntity() instanceof Player player)) {
            return;
        }
        PlayerData data = data(player);
        if (data.fallArmed() && (event.isCancelled() || event.getFinalDamage() <= 0D)) {
            flag(player, CheckType.NOFALL, "chute annulee");
        }
        data.fallArmed(false);
    }

    @EventHandler
    public void onResurrect(EntityResurrectEvent event) {
        if (!event.isCancelled() && event.getEntity() instanceof Player player) {
            data(player).totem();
        }
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        data(player).death();
        data(player).fallArmed(false);
        data(player).clearVelocity();
        Player killer = player.getKiller();
        if (killer != null && !killer.equals(player)) {
            data(killer).kill();
            recordKillChain(killer);
        }
    }

    /** 43 : alerte staff quand un joueur enchnes les kills en peu de temps. */
    private void recordKillChain(Player killer) {
        long now = System.currentTimeMillis();
        int seconds = Math.max(1, cfgInt("kill-chain.seconds", 10));
        long windowMs = seconds * 1000L;
        int threshold = Math.max(2, cfgInt("kill-chain.kills", 3));
        java.util.Deque<Long> times = killTimes.computeIfAbsent(
                killer.getUniqueId(), id -> new java.util.ArrayDeque<>());
        while (!times.isEmpty() && now - times.peekFirst() > windowMs) {
            times.pollFirst();
        }
        times.addLast(now);
        if (times.size() >= threshold) {
            flag(killer, CheckType.KILLCHAIN, times.size() + " kills en " + seconds + "s");
            times.clear();
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        PlayerData data = data(event.getPlayer());
        data.graceUntil(System.currentTimeMillis() + GRACE_MILLIS);
        data.lastGround(event.getPlayer().getLocation().clone());
        data.lastLocation(event.getPlayer().getLocation().clone());
        data.recordTrail(event.getPlayer().getLocation(), System.currentTimeMillis());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        players.remove(event.getPlayer().getUniqueId());
        killTimes.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onTeleport(PlayerTeleportEvent event) {
        PlayerData data = data(event.getPlayer());
        data.graceUntil(System.currentTimeMillis() + GRACE_MILLIS);
        data.ascendingTicks(0);
        data.speedTicks(0);
        data.hoverTicks(0);
        data.airTicks(0);
        data.gravityTicks(0);
        data.reachBuffer(0);
        data.lookBuffer(0);
        data.lastDy(0D);
        data.clearVelocity();
        data.clearTrail();
        if (event.getTo() != null) {
            data.recordTrail(event.getTo(), System.currentTimeMillis());
        }
        data.lastGround(event.getTo() == null ? null : event.getTo().clone());
        data.lastLocation(event.getTo() == null ? null : event.getTo().clone());
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        PlayerData data = data(event.getPlayer());
        data.graceUntil(System.currentTimeMillis() + GRACE_MILLIS);
        data.clearVelocity();
        data.clearTrail();
    }
}
