package com.churos.bedwars;

import com.churos.ChurosSMP;
import com.churos.core.Items;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Objets BedWars 100 % custom (111) : equipement et ressources aux capacites
 * speciales, exclusifs a la boutique BedWars.
 */
public final class BedWarsCustomItems implements Listener {

    public enum Kind {
        THUNDER_BLADE(Material.IRON_SWORD, "&e&lSabre du tonnerre", "Sabre du tonnerre",
                8, Material.DIAMOND, "Frappe bonus + eclair (recharge 4 s)."),
        EXPLOSIVE_BOW(Material.BOW, "&c&lArc explosif", "Arc explosif",
                8, Material.DIAMOND, "Les fleches explosent a l'impact."),
        HEAL_APPLE(Material.GOLDEN_APPLE, "&d&lPomme de vie", "Pomme de vie",
                2, Material.DIAMOND, "Soin puissant, regeneration et absorption."),
        RECALL_PEARL(Material.ENDER_PEARL, "&b&lPerle de rappel", "Perle de rappel",
                4, Material.DIAMOND, "Retour immediat au spawn de ton equipe."),
        ICE_STAFF(Material.STICK, "&b&lBaton de glace", "Baton de glace",
                6, Material.DIAMOND, "Givre l'ennemi le plus proche (recharge 15 s)."),
        SMOKE_BOMB(Material.FIREWORK_STAR, "&7&lBombe fumee", "Bombe fumee",
                3, Material.DIAMOND, "Invisibilite et vitesse pendant 5 s.");

        private final Material material;
        private final String display;
        private final String plain;
        private final int cost;
        private final Material currency;
        private final String description;

        Kind(Material material, String display, String plain, int cost, Material currency, String description) {
            this.material = material;
            this.display = display;
            this.plain = plain;
            this.cost = cost;
            this.currency = currency;
            this.description = description;
        }

        public Material material() {
            return material;
        }

        public String display() {
            return display;
        }

        public String plain() {
            return plain;
        }

        public int cost() {
            return cost;
        }

        public Material currency() {
            return currency;
        }

        public String description() {
            return description;
        }
    }

    private final ChurosSMP plugin;
    private final BedWarsGame game;
    private final NamespacedKey itemKey;
    private final NamespacedKey explosiveKey;
    private final Map<UUID, Long> cooldowns = new HashMap<>();

    public BedWarsCustomItems(ChurosSMP plugin, BedWarsGame game) {
        this.plugin = plugin;
        this.game = game;
        this.itemKey = new NamespacedKey(plugin, "bw_custom");
        this.explosiveKey = new NamespacedKey(plugin, "bw_explosive");
    }

    public ItemStack create(Kind kind) {
        List<String> lore = List.of(
                "&8▬▬▬▬▬▬▬▬▬▬▬▬",
                "&7" + kind.description(),
                kind == Kind.ICE_STAFF ? "&7Objet reutilisable." : "&7Objet a usage unique.",
                "&8▬▬▬▬▬▬▬▬▬▬▬▬");
        ItemStack item = Items.of(kind.material(), kind.display(), lore, 1, true);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.getPersistentDataContainer().set(itemKey, PersistentDataType.STRING, kind.name());
            item.setItemMeta(meta);
        }
        return item;
    }

    public Kind kindOf(ItemStack item) {
        if (item == null || item.getType().isAir()) {
            return null;
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return null;
        }
        String raw = meta.getPersistentDataContainer().get(itemKey, PersistentDataType.STRING);
        if (raw == null) {
            return null;
        }
        try {
            return Kind.valueOf(raw);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private boolean cooling(Player player, long seconds) {
        long now = System.currentTimeMillis();
        Long until = cooldowns.get(player.getUniqueId());
        if (until != null && now < until) {
            plugin.msg().sendRaw(player, plugin.msg().prefix()
                    + "&cRecharge : &f" + ((until - now + 999L) / 1000L) + "s");
            return true;
        }
        cooldowns.put(player.getUniqueId(), now + seconds * 1000L);
        return false;
    }

    private void consume(Player player, ItemStack item) {
        if (item.getAmount() <= 1) {
            player.getInventory().setItemInMainHand(null);
        } else {
            item.setAmount(item.getAmount() - 1);
            player.getInventory().setItemInMainHand(item);
        }
    }

    // ------------------------------------------------------------- interactions

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        Player player = event.getPlayer();
        ItemStack item = event.getItem();
        Kind kind = kindOf(item);
        if (kind == null || !game.isPlaying(player)) {
            return;
        }
        TeamColor team = game.teamOf(player);
        if (team == null) {
            return;
        }
        switch (kind) {
            case RECALL_PEARL -> {
                event.setCancelled(true);
                Location spawn = game.arena().spawn(team);
                if (spawn == null) {
                    plugin.msg().sendRaw(player, plugin.msg().prefix() + "&cSpawn d'equipe introuvable.");
                    return;
                }
                consume(player, item);
                player.setFallDistance(0F);
                player.teleport(spawn);
                player.getWorld().spawnParticle(Particle.PORTAL, player.getLocation(), 30, 0.4, 0.8, 0.4);
                player.playSound(player.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 0.8F, 1.3F);
                plugin.msg().sendRaw(player, plugin.msg().prefix() + "&bPerle de rappel : retour a la base !");
            }
            case ICE_STAFF -> {
                event.setCancelled(true);
                if (cooling(player, 15)) {
                    return;
                }
                Player target = null;
                double best = 12D * 12D;
                for (Player other : player.getWorld().getPlayers()) {
                    if (other.equals(player) || !game.isPlaying(other)) {
                        continue;
                    }
                    TeamColor otherTeam = game.teamOf(other);
                    if (otherTeam == null || otherTeam == team) {
                        continue;
                    }
                    double distance = other.getLocation().distanceSquared(player.getLocation());
                    if (distance < best) {
                        best = distance;
                        target = other;
                    }
                }
                if (target == null) {
                    cooldowns.remove(player.getUniqueId());
                    plugin.msg().sendRaw(player, plugin.msg().prefix() + "&cAucun ennemi a portee (12 blocs).");
                    return;
                }
                target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 80, 2, true, true));
                target.addPotionEffect(new PotionEffect(PotionEffectType.MINING_FATIGUE, 80, 1, true, true));
                target.getWorld().spawnParticle(Particle.SNOWFLAKE, target.getLocation().add(0, 1, 0),
                        30, 0.4, 0.7, 0.4);
                target.playSound(target.getLocation(), Sound.BLOCK_GLASS_BREAK, 0.8F, 1.5F);
                plugin.msg().sendRaw(player, plugin.msg().prefix() + "&bBaton de glace : &f"
                        + target.getName() + " &best gele !");
            }
            case SMOKE_BOMB -> {
                event.setCancelled(true);
                consume(player, item);
                player.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, 100, 0, true, false));
                player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 100, 1, true, false));
                player.getWorld().spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, player.getLocation().add(0, 1, 0),
                        25, 0.6, 0.5, 0.6, 0.02);
                player.playSound(player.getLocation(), Sound.ENTITY_GENERIC_EXTINGUISH_FIRE, 0.8F, 1.2F);
                plugin.msg().sendRaw(player, plugin.msg().prefix() + "&7Bombe fumee : furtivite 5 s !");
            }
            default -> {
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player attacker) || !(event.getEntity() instanceof Player victim)) {
            return;
        }
        if (!game.isPlaying(attacker) || !game.isPlaying(victim)) {
            return;
        }
        TeamColor attackerTeam = game.teamOf(attacker);
        TeamColor victimTeam = game.teamOf(victim);
        if (attackerTeam == null || victimTeam == null || attackerTeam == victimTeam) {
            return;
        }
        if (kindOf(attacker.getInventory().getItemInMainHand()) != Kind.THUNDER_BLADE) {
            return;
        }
        if (cooling(attacker, 4)) {
            return;
        }
        event.setDamage(event.getDamage() + 3.0D);
        victim.getWorld().strikeLightningEffect(victim.getLocation());
        victim.playSound(victim.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.6F, 1.4F);
        plugin.msg().sendRaw(attacker, plugin.msg().prefix() + "&eSabre du tonnerre : &f+3 degats !");
    }

    @EventHandler
    public void onConsume(PlayerItemConsumeEvent event) {
        if (kindOf(event.getItem()) != Kind.HEAL_APPLE) {
            return;
        }
        Player player = event.getPlayer();
        if (!game.isPlaying(player)) {
            return;
        }
        var attribute = player.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH);
        double max = attribute == null ? 20D : attribute.getValue();
        player.setHealth(Math.min(max, player.getHealth() + 6D));
        player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 160, 1, true, true));
        player.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 400, 2, true, true));
        player.playSound(player.getLocation(), Sound.ITEM_TOTEM_USE, 0.5F, 1.6F);
        plugin.msg().sendRaw(player, plugin.msg().prefix() + "&dPomme de vie : soin et absorption !");
    }

    @EventHandler
    public void onShoot(EntityShootBowEvent event) {
        if (!(event.getEntity() instanceof Player player) || !game.isPlaying(player)) {
            return;
        }
        if (kindOf(event.getBow()) != Kind.EXPLOSIVE_BOW) {
            return;
        }
        event.getProjectile().getPersistentDataContainer()
                .set(explosiveKey, PersistentDataType.STRING, "1");
    }

    @EventHandler
    public void onProjectileHit(ProjectileHitEvent event) {
        if (event.getEntity().getPersistentDataContainer()
                .get(explosiveKey, PersistentDataType.STRING) == null) {
            return;
        }
        Location hit = event.getEntity().getLocation();
        World world = hit.getWorld();
        if (world == null) {
            return;
        }
        Player shooter = event.getEntity().getShooter() instanceof Player player ? player : null;
        TeamColor team = shooter == null ? null : game.teamOf(shooter);
        world.spawnParticle(Particle.EXPLOSION, hit, 1, 0, 0, 0, 0);
        world.playSound(hit, Sound.ENTITY_GENERIC_EXPLODE, 0.9F, 1.2F);
        for (Player nearby : world.getPlayers()) {
            if (!game.isPlaying(nearby) || nearby.equals(shooter)) {
                continue;
            }
            TeamColor otherTeam = game.teamOf(nearby);
            if (otherTeam == null || (team != null && otherTeam == team)) {
                continue;
            }
            if (nearby.getLocation().distanceSquared(hit) <= 3.5D * 3.5D) {
                nearby.damage(6.0D, shooter);
            }
        }
        event.getEntity().remove();
    }
}
