package com.nthcore.shards;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Items;
import com.nthcore.core.Text;
import com.nthcore.gui.Gui;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Boutique de shards : foreuse, spawners et objets utiles. */
public final class ShardShopGui extends Gui {

    private static final int MAX_OFFERS = 21;

    private final ShardsModule module;

    public ShardShopGui(NTHCore plugin, ShardsModule module, Player player) {
        super(plugin, player);
        this.module = module;
    }

    @Override
    public String title() {
        return plugin.msg().text("shards.shop-title");
    }

    @Override
    public int rows() {
        // 4 lignes jusqu'a 14 offres (7 par ligne), 5 lignes au-dela.
        return offers().size() <= 14 ? 4 : 5;
    }

    @Override
    public void render() {
        frame();
        long balance = module.balance(player.getUniqueId());
        set(4, Items.glowButton(Material.AMETHYST_SHARD, "&b&lBoutique de Shards", List.of(
                "&7Solde : " + ShardsModule.display(balance),
                "&7+1 shard / " + module.minutesPerShard() + " min &8• &7" + module.killReward()
                        + " / elimination")));
        List<ShardOffer> offers = offers();
        int total = Math.min(offers.size(), MAX_OFFERS);
        int index = 0;
        for (int rowOffset = 0; index < total; rowOffset++) {
            int count = Math.min(7, total - index);
            int[] slots = centeredSlots(1 + rowOffset, count);
            for (int i = 0; i < count; i++) {
                ShardOffer offer = offers.get(index++);
                set(slots[i], display(offer, balance), event -> buy(offer));
            }
        }
        closeButton(centeredSlots(rows() - 1, 1)[0]);
    }

    private List<ShardOffer> offers() {
        List<ShardOffer> offers = new ArrayList<>();
        for (Map<?, ?> entry : plugin.cfg().get("shards").maps("shop")) {
            ShardOffer offer = ShardOffer.parse(entry);
            if (offer != null) {
                offers.add(offer);
            }
        }
        return offers;
    }

    private ItemStack display(ShardOffer offer, long balance) {
        boolean affordable = balance >= offer.price();
        List<String> lore = new ArrayList<>(offer.lore());
        lore.add("&7Prix : " + (affordable ? "&a" : "&c") + ShardsModule.display(offer.price()));
        if (!affordable) {
            lore.add("&cShards insuffisants");
        }
        ItemStack item = Items.plain(offer.material(), offer.name(), lore, offer.amount());
        applyEnchants(item, offer);
        return item;
    }

    private void applyEnchants(ItemStack item, ShardOffer offer) {
        if (offer.enchantments().isEmpty() || item.getItemMeta() == null) {
            return;
        }
        ItemMeta meta = item.getItemMeta();
        for (Map.Entry<String, Integer> entry : offer.enchantments().entrySet()) {
            Enchantment enchantment = enchantment(entry.getKey());
            if (enchantment != null && entry.getValue() > 0) {
                meta.addEnchant(enchantment, entry.getValue(), true);
            }
        }
        item.setItemMeta(meta);
    }

    private static Enchantment enchantment(String name) {
        String key = name.toLowerCase(Locale.ROOT).replace(' ', '_');
        Enchantment found = Enchantment.getByName(key.toUpperCase(Locale.ROOT));
        if (found != null) {
            return found;
        }
        return switch (key) {
            case "efficiency" -> Enchantment.EFFICIENCY;
            case "unbreaking" -> Enchantment.UNBREAKING;
            case "mending" -> Enchantment.MENDING;
            case "sharpness" -> Enchantment.SHARPNESS;
            case "protection" -> Enchantment.PROTECTION;
            case "fortune" -> Enchantment.FORTUNE;
            case "looting" -> Enchantment.LOOTING;
            case "silk_touch" -> Enchantment.SILK_TOUCH;
            default -> null;
        };
    }

    private void buy(ShardOffer offer) {
        long balance = module.balance(player.getUniqueId());
        if (balance < offer.price()) {
            plugin.msg().send(player, "shards.not-enough",
                    "price", String.valueOf(offer.price()), "balance", String.valueOf(balance));
            Fx.error(player);
            return;
        }
        ItemStack item = Items.plain(offer.material(), offer.name(), offer.lore(), offer.amount());
        applyEnchants(item, offer);
        if (!Items.hasSpace(player, item, item.getAmount())) {
            plugin.msg().send(player, "shards.no-space");
            Fx.error(player);
            return;
        }
        if (!module.remove(player.getUniqueId(), offer.price())) {
            Fx.error(player);
            return;
        }
        Items.give(player, item);
        plugin.msg().send(player, "shards.bought", "item", Text.plain(offer.name()),
                "price", String.valueOf(offer.price()));
        Fx.success(player);
        refresh();
    }

    public record ShardOffer(String id, Material material, int amount, int price, String name,
                             List<String> lore, Map<String, Integer> enchantments) {

        static ShardOffer parse(Map<?, ?> entry) {
            Object raw = entry.get("material");
            Material material = raw == null ? null : Material.matchMaterial(String.valueOf(raw));
            if (material == null) {
                return null;
            }
            String id = entry.get("id") == null ? material.name().toLowerCase(Locale.ROOT) : String.valueOf(entry.get("id"));
            int amount = entry.get("amount") instanceof Number n ? Math.max(1, n.intValue()) : 1;
            int price = entry.get("price") instanceof Number n ? Math.max(1, n.intValue()) : 1;
            String name = entry.get("name") == null ? "&f" + Text.niceMaterial(material.name()) : String.valueOf(entry.get("name"));
            List<String> lore = new ArrayList<>();
            if (entry.get("lore") instanceof List<?> list) {
                for (Object line : list) {
                    lore.add(String.valueOf(line));
                }
            }
            Map<String, Integer> enchants = new java.util.LinkedHashMap<>();
            if (entry.get("enchantments") instanceof Map<?, ?> map) {
                for (Map.Entry<?, ?> e : map.entrySet()) {
                    if (e.getValue() instanceof Number n) {
                        enchants.put(String.valueOf(e.getKey()), n.intValue());
                    }
                }
            }
            return new ShardOffer(id, material, amount, price, Text.color(name), lore, enchants);
        }
    }
}
