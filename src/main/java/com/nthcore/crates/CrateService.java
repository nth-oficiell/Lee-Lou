package com.nthcore.crates;

import com.nthcore.NTHCore;
import com.nthcore.core.Conf;
import com.nthcore.core.Fx;
import com.nthcore.core.Items;
import com.nthcore.core.Text;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Coeur du systeme de caisses : definitions, cles, tirage pondere et
 * distribution des recompenses. Une cle est toujours consommee avant le
 * tirage, et la recompense est donnee ou conservee pour la prochaine
 * connexion : aucun objet n'est perdu.
 */
public final class CrateService implements Listener {

    private final NTHCore plugin;
    private final Random random = new Random();
    private final NamespacedKey keyTag;
    private final Map<UUID, CrateOpenGui> active = new LinkedHashMap<>();
    private final Map<UUID, List<ItemStack>> pending = new LinkedHashMap<>();

    private Map<String, Crate> crates = Map.of();
    private Material keyMaterial = Material.TRIPWIRE_HOOK;

    public CrateService(NTHCore plugin) {
        this.plugin = plugin;
        this.keyTag = new NamespacedKey(plugin, "crate_key");
    }

    // ------------------------------------------------------------- chargement

    public void load() {
        Conf conf = plugin.cfg().get("crates");
        conf.reload();
        Material configured = Material.matchMaterial(conf.str("key-material", "TRIPWIRE_HOOK"));
        this.keyMaterial = configured == null ? Material.TRIPWIRE_HOOK : configured;

        Map<String, Crate> loaded = new LinkedHashMap<>();
        for (String id : conf.keys("crates")) {
            String path = "crates." + id;
            String name = conf.str(path + ".name", "&b&lCaisse " + id);
            Material icon = Material.matchMaterial(conf.str(path + ".icon", "CHEST"));
            if (icon == null || icon.isAir()) {
                icon = Material.CHEST;
            }
            String keyName = conf.str(path + ".key-name", "&b&lClé " + Text.plain(name));
            String blockName = conf.str(path + ".block", "");
            Material block = blockName.isBlank() ? null : Material.matchMaterial(blockName);

            List<CrateReward> rewards = new ArrayList<>();
            for (Map<?, ?> map : conf.maps(path + ".rewards")) {
                Object rawMaterial = map.get("material");
                Material material = rawMaterial == null ? null
                        : Material.matchMaterial(String.valueOf(rawMaterial));
                int amount = number(map.get("amount"), 1);
                int weight = number(map.get("weight"), 1);
                String rewardName = map.get("name") == null ? null : String.valueOf(map.get("name"));
                if (material == null || material.isAir() || amount <= 0) {
                    continue;
                }
                rewards.add(new CrateReward(material, Math.min(2304, amount),
                        Math.max(1, weight), rewardName));
            }
            loaded.put(id.toLowerCase(Locale.ROOT),
                    new Crate(id.toLowerCase(Locale.ROOT), name, icon, keyName, block, rewards));
        }
        this.crates = Collections.unmodifiableMap(loaded);
        if (loaded.isEmpty()) {
            plugin.getLogger().warning("Aucune caisse configuree dans crates.yml.");
        } else {
            plugin.getLogger().info("Caisses chargees : " + loaded.size() + ".");
        }
    }

    private int number(Object value, int fallback) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value instanceof String text) {
            try {
                return Integer.parseInt(text.trim());
            } catch (NumberFormatException ignored) {
                return fallback;
            }
        }
        return fallback;
    }

    // ---------------------------------------------------------------- lecture

    public Collection<Crate> crates() {
        return crates.values();
    }

    public Crate crate(String id) {
        return id == null ? null : crates.get(id.toLowerCase(Locale.ROOT));
    }

    public Material keyMaterial() {
        return keyMaterial;
    }

    // ------------------------------------------------------------------- cles

    public int keys(Player player, Crate crate) {
        int total = 0;
        for (ItemStack item : player.getInventory().getContents()) {
            if (item != null && item.getAmount() > 0 && crateId(item).equalsIgnoreCase(crate.id())) {
                total += item.getAmount();
            }
        }
        return total;
    }

    private String crateId(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return "";
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return "";
        }
        String value = meta.getPersistentDataContainer().get(keyTag, PersistentDataType.STRING);
        return value == null ? "" : value;
    }

    public ItemStack keyItem(Crate crate, int amount) {
        int max = Math.max(1, keyMaterial.getMaxStackSize());
        int stack = Math.max(1, Math.min(max, amount));
        ItemStack item = Items.of(keyMaterial, crate.keyName(),
                List.of("&7Clé de caisse &8» &f" + Text.plain(crate.name()),
                        "", "&eClic droit sur la caisse pour l'ouvrir."), stack, true);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.getPersistentDataContainer().set(keyTag, PersistentDataType.STRING, crate.id());
            item.setItemMeta(meta);
        }
        return item;
    }

    public void giveKeys(Player target, Crate crate, int amount) {
        int left = Math.max(1, Math.min(2304, amount));
        int max = Math.max(1, keyMaterial.getMaxStackSize());
        while (left > 0) {
            int chunk = Math.min(max, left);
            Items.give(target, keyItem(crate, chunk));
            left -= chunk;
        }
    }

    private boolean removeKey(Player player, Crate crate) {
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            ItemStack item = inventory.getItem(slot);
            if (item == null || item.getAmount() <= 0 || !crateId(item).equalsIgnoreCase(crate.id())) {
                continue;
            }
            if (item.getAmount() <= 1) {
                inventory.setItem(slot, null);
            } else {
                item.setAmount(item.getAmount() - 1);
                inventory.setItem(slot, item);
            }
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ tirage

    public CrateReward roll(Crate crate) {
        int total = crate.totalWeight();
        if (total <= 0) {
            return null;
        }
        int value = random.nextInt(total);
        for (CrateReward reward : crate.rewards()) {
            if (!reward.valid()) {
                continue;
            }
            value -= reward.weight();
            if (value < 0) {
                return reward;
            }
        }
        return crate.rewards().isEmpty() ? null : crate.rewards().get(0);
    }

    /** Ouvre une caisse : verifie la cle, la consomme puis lance l'animation. */
    public boolean open(Player player, Crate crate) {
        if (player == null || crate == null) {
            return false;
        }
        if (active.containsKey(player.getUniqueId())) {
            plugin.msg().sendRaw(player, plugin.msg().prefix()
                    + "&cUne caisse est déjà en cours d'ouverture.");
            return false;
        }
        if (crate.rewards().isEmpty()) {
            plugin.msg().send(player, "crate.disabled", "crate", Text.plain(crate.name()));
            Fx.error(player);
            return false;
        }
        if (keys(player, crate) <= 0) {
            plugin.msg().send(player, "crate.no-key", "crate", Text.plain(crate.name()));
            Fx.error(player);
            return false;
        }
        CrateReward reward = roll(crate);
        if (reward == null || !removeKey(player, crate)) {
            plugin.msg().send(player, "crate.disabled", "crate", Text.plain(crate.name()));
            Fx.error(player);
            return false;
        }
        plugin.msg().send(player, "crate.opened", "crate", Text.plain(crate.name()));
        Fx.success(player);
        CrateOpenGui gui = new CrateOpenGui(plugin, this, player, crate, reward);
        active.put(player.getUniqueId(), gui);
        gui.start();
        return true;
    }

    /** Fin d'animation : donne la recompense, ou la garde pour la reconnexion. */
    void complete(Player player, Crate crate, CrateReward reward, CrateOpenGui gui) {
        active.remove(player.getUniqueId(), gui);
        String rewardName = reward.name() == null || reward.name().isBlank()
                ? Text.niceMaterial(reward.material().name()) + " x" + reward.amount()
                : Text.plain(reward.name());
        if (grant(player, reward)) {
            plugin.msg().send(player, "crate.reward",
                    "crate", Text.plain(crate.name()), "reward", rewardName);
            Fx.money(player);
        } else {
            plugin.msg().send(player, "crate.reward",
                    "crate", Text.plain(crate.name()), "reward", rewardName + " (livraison à ta prochaine connexion)");
        }
    }

    /** Donne la recompense ; retourne false si le joueur est hors ligne. */
    private boolean grant(Player player, CrateReward reward) {
        List<ItemStack> stacks = stacks(reward);
        if (player == null || !player.isOnline()) {
            if (player != null) {
                pending.computeIfAbsent(player.getUniqueId(), key -> new ArrayList<>()).addAll(stacks);
            }
            return false;
        }
        for (ItemStack stack : stacks) {
            Items.give(player, stack);
        }
        return true;
    }

    private List<ItemStack> stacks(CrateReward reward) {
        List<ItemStack> out = new ArrayList<>();
        int left = Math.max(1, reward.amount());
        int max = Math.max(1, reward.material().getMaxStackSize());
        while (left > 0) {
            int chunk = Math.min(max, left);
            out.add(Items.plain(reward.material(), reward.name(), null, chunk));
            left -= chunk;
        }
        return out;
    }

    // ---------------------------------------------------------------- events

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        List<ItemStack> waiting = pending.remove(event.getPlayer().getUniqueId());
        if (waiting == null || waiting.isEmpty()) {
            return;
        }
        for (ItemStack stack : waiting) {
            Items.give(event.getPlayer(), stack);
        }
        plugin.msg().sendRaw(event.getPlayer(), plugin.msg().prefix()
                + "&aTes récompenses de caisse en attente ont été livrées.");
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getClickedBlock() == null) {
            return;
        }
        Material type = event.getClickedBlock().getType();
        for (Crate crate : crates.values()) {
            if (!crate.hasBlock() || crate.block() != type) {
                continue;
            }
            event.setCancelled(true);
            Player player = event.getPlayer();
            if (!player.hasPermission("nthcore.crate.use")) {
                plugin.msg().send(player, "general.no-permission");
                return;
            }
            open(player, crate);
            return;
        }
    }

    // ---------------------------------------------------------------- arret

    public void shutdown() {
        for (CrateOpenGui gui : new ArrayList<>(active.values())) {
            gui.finishNow();
        }
        active.clear();
        for (Map.Entry<UUID, List<ItemStack>> entry : pending.entrySet()) {
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player != null && player.isOnline()) {
                for (ItemStack stack : entry.getValue()) {
                    Items.give(player, stack);
                }
            }
        }
        pending.clear();
    }

    public void openGui(Player player) {
        new CrateGui(plugin, this, player).open();
    }
}
