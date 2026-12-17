package com.nthcore.orders;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Items;
import com.nthcore.core.Module;
import com.nthcore.core.OrderBridge;
import com.nthcore.core.Text;
import com.nthcore.model.MarketOrder;
import com.nthcore.orders.command.OrdersCommand;
import com.nthcore.orders.gui.OrdersGui;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Marche des commandes d'achat entre joueurs.
 *
 * Le montant total d'une commande est reserve des sa creation. Quand un joueur
 * remplit une commande, il est paye depuis cette reserve : l'argent ne peut
 * donc jamais etre depense deux fois. Toutes les mutations passent par un
 * verrou unique et verifient a nouveau l'etat en base.
 */
public final class OrdersModule implements Module, OrderBridge, Listener {

    private final NTHCore plugin;
    private final Object lock = new Object();

    public OrdersModule(NTHCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public String id() {
        return "orders";
    }

    @Override
    public void enable() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
        plugin.command("orders", new OrdersCommand(plugin, this));
    }

    @Override
    public void disable() {
    }

    @Override
    public String status() {
        return "commandes ouvertes : " + plugin.marketDao().countOpenOrders();
    }

    public void open(Player player) {
        new OrdersGui(plugin, player, this, null).open();
    }

    public void openSearch(Player player, String query) {
        new OrdersGui(plugin, player, this, query).open();
    }

    public void openOwn(Player player) {
        new com.nthcore.orders.gui.OwnOrdersGui(plugin, player, this).open();
    }

    public void openHistory(Player player) {
        new com.nthcore.orders.gui.OrderHistoryGui(plugin, player).open();
    }

    public List<MarketOrder> browse() {
        return plugin.marketDao().openOrders(1000, 0);
    }

    public List<MarketOrder> browse(Material material) {
        return plugin.marketDao().openOrdersByMaterial(material);
    }

    public List<MarketOrder> search(String query) {
        String needle = query == null ? "" : query.trim().toLowerCase(java.util.Locale.ROOT);
        return browse().stream()
                .filter(order -> needle.isEmpty()
                        || order.material().name().toLowerCase(java.util.Locale.ROOT).contains(needle)
                        || Text.niceMaterial(order.material().name()).toLowerCase(java.util.Locale.ROOT).contains(needle))
                .toList();
    }

    public List<MarketOrder> ownOrders(Player player) {
        return plugin.marketDao().ordersByOwner(player.getUniqueId());
    }

    // ------------------------------------------------------------ remplissage

    /** Remplit une commande precise avec les objets de l'inventaire du joueur. */
    public int fillFromInventory(Player seller, long orderId) {
        synchronized (lock) {
            MarketOrder order = plugin.marketDao().order(orderId);
            if (order == null || order.remaining() <= 0) {
                plugin.msg().send(seller, "orders.full");
                return 0;
            }
            if (order.owner().equals(seller.getUniqueId())) {
                plugin.msg().send(seller, "orders.own-order");
                return 0;
            }
            int available = Items.count(seller, order.material());
            if (available <= 0) {
                plugin.msg().sendRaw(seller, plugin.msg().prefix() + "&cTu n'as aucun &f"
                        + Text.niceMaterial(order.material().name()) + " &cdans ton inventaire.");
                Fx.error(seller);
                return 0;
            }
            int quantity = Math.min(available, order.remaining());
            if (!Items.remove(seller, order.material(), quantity)) {
                plugin.msg().sendRaw(seller, plugin.msg().prefix() + "&cTu n'as pas assez d'objets.");
                Fx.error(seller);
                return 0;
            }
            int done = fill(order, seller, quantity);
            if (done < quantity) {
                Items.give(seller, new org.bukkit.inventory.ItemStack(order.material(), quantity - done));
            }
            if (done > 0) {
                plugin.msg().send(seller, "orders.filled",
                        "amount", done,
                        "item", Text.niceMaterial(order.material().name()),
                        "total", Text.money(netAfterTax(order.unitPrice() * done)));
                Fx.money(seller);
            }
            return done;
        }
    }

    /**
     * Remplit les meilleures commandes pour un materiau. Les objets sont deja
     * retires de l'inventaire par l'appelant ; le vendeur est paye ici.
     */
    @Override
    public int fillOrders(Player seller, Material material, int amount) {
        return fillOrdersAtLeastNet(seller, material, amount, -1L);
    }

    @Override
    public int fillOrdersAtLeastNet(Player seller, Material material, int amount, long minNetUnitPrice) {
        if (seller == null || material == null || amount <= 0) {
            return 0;
        }
        synchronized (lock) {
            int left = amount;
            int filled = 0;
            for (MarketOrder order : plugin.marketDao().openOrdersByMaterial(material)) {
                if (left <= 0) {
                    break;
                }
                if (order.owner().equals(seller.getUniqueId())) {
                    continue;
                }
                // Ne remplir que les commandes plus interessantes que la boutique.
                if (netAfterTax(order.unitPrice()) <= minNetUnitPrice) {
                    continue;
                }
                try {
                    int done = fill(order, seller, Math.min(left, order.remaining()));
                    filled += done;
                    left -= done;
                } catch (RuntimeException e) {
                    plugin.getLogger().warning("Remplissage de la commande #" + order.id()
                            + " impossible : " + e.getMessage());
                    break;
                }
            }
            return filled;
        }
    }

    @Override
    public long bestUnitPrice(Material material) {
        if (material == null) {
            return 0L;
        }
        List<MarketOrder> orders = plugin.marketDao().openOrdersByMaterial(material);
        return orders.isEmpty() ? 0L : orders.get(0).unitPrice();
    }

    /** Execute le paiement et la mise a jour d'une commande. Doit etre verrouille. */
    private int fill(MarketOrder order, Player seller, int quantity) {
        MarketOrder current = plugin.marketDao().order(order.id());
        if (current == null || current.remaining() <= 0) {
            return 0;
        }
        int done = Math.min(quantity, current.remaining());
        if (done <= 0) {
            return 0;
        }
        long gross = current.unitPrice() * done;
        double taxPercent = plugin.cfg().main().dec("orders.tax-percent", 2D);
        long tax = plugin.economy().taxPercent(gross, taxPercent);
        long net = Math.max(0L, gross - tax);

        // Mettre a jour la commande en base avant de payer le vendeur.
        try {
            plugin.marketDao().setRemaining(current.id(), current.remaining() - done);
            plugin.marketDao().logFill(current.id(), seller.getUniqueId(), seller.getName(), done, gross);
        } catch (RuntimeException e) {
            try {
                plugin.marketDao().setRemaining(current.id(), current.remaining());
            } catch (RuntimeException ignored) {
                // La commande garde son etat precedent.
            }
            plugin.msg().send(seller, "general.database-error");
            return 0;
        }

        plugin.economy().deposit(seller.getUniqueId(), net);
        plugin.economy().log(seller.getUniqueId(), "COMMANDE", net, "Commande #" + current.id());
        if (tax > 0) {
            plugin.economy().log(seller.getUniqueId(), "TAXE", -tax, "Taxe commande #" + current.id());
        }

        // Les objets achetes appartiennent a l'acheteur : livraison immediate
        // s'il est en ligne, sinon boite de livraison persistante.
        deliverToOwner(current.owner(), current.material(), done);

        Player owner = Bukkit.getPlayer(current.owner());
        if (owner != null && plugin.cfg().main().bool("orders.notify", true)) {
            plugin.msg().send(owner, "orders.delivered",
                    "amount", done,
                    "item", Text.niceMaterial(current.material().name()));
            Fx.money(owner);
        }
        return done;
    }

    /** Livre des objets au proprietaire d'une commande, en ligne ou non. */
    private void deliverToOwner(UUID ownerId, Material material, int amount) {
        int remaining = amount;
        Player owner = Bukkit.getPlayer(ownerId);
        if (owner != null) {
            int max = Math.max(1, material.getMaxStackSize());
            while (remaining > 0) {
                int chunk = Math.min(max, remaining);
                Map<Integer, ItemStack> left = owner.getInventory().addItem(new ItemStack(material, chunk));
                int leftover = 0;
                for (ItemStack stack : left.values()) {
                    leftover += stack.getAmount();
                }
                remaining -= (chunk - leftover);
                if (leftover > 0) {
                    break;
                }
            }
        }
        if (remaining > 0) {
            plugin.marketDao().addDelivery(ownerId, material, remaining);
            if (owner != null) {
                plugin.msg().sendRaw(owner, plugin.msg().prefix() + "&eTon inventaire est plein : &f"
                        + remaining + "x " + Text.niceMaterial(material.name())
                        + " &esont conserves dans ta boite de livraison.");
            }
        }
    }

    /** Remet les objets en attente a la connexion du joueur. */
    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        var pending = plugin.marketDao().deliveries(player.getUniqueId());
        if (pending.isEmpty()) {
            return;
        }
        int delivered = 0;
        for (var delivery : pending) {
            int left = delivery.amount();
            int max = Math.max(1, delivery.material().getMaxStackSize());
            while (left > 0) {
                int chunk = Math.min(max, left);
                Map<Integer, ItemStack> rest = player.getInventory().addItem(new ItemStack(delivery.material(), chunk));
                int leftover = 0;
                for (ItemStack stack : rest.values()) {
                    leftover += stack.getAmount();
                }
                left -= (chunk - leftover);
                if (leftover > 0) {
                    break;
                }
            }
            int given = delivery.amount() - left;
            delivered += given;
            plugin.marketDao().setDelivery(player.getUniqueId(), delivery.material(), left);
        }
        if (delivered > 0) {
            plugin.msg().send(player, "orders.delivery-pending", "amount", delivered);
        }
    }

    private long netAfterTax(long gross) {
        double taxPercent = plugin.cfg().main().dec("orders.tax-percent", 2D);
        long tax = plugin.economy().taxPercent(gross, taxPercent);
        return Math.max(0L, gross - tax);
    }

    // -------------------------------------------------------------- annulation

    public boolean cancel(Player player, long orderId) {
        synchronized (lock) {
            MarketOrder order = plugin.marketDao().order(orderId);
            if (order == null || order.remaining() <= 0) {
                plugin.msg().send(player, "orders.full");
                return false;
            }
            boolean staff = player.hasPermission("nthcore.orders.cancel.others");
            if (!order.owner().equals(player.getUniqueId()) && !staff) {
                plugin.msg().send(player, "general.no-permission");
                return false;
            }
            long refund = order.unitPrice() * order.remaining();
            // La commande reste en base avec remaining = 0 pour conserver
            // l'historique des remplissages deja effectues.
            plugin.marketDao().setRemaining(order.id(), 0);
            if (refund > 0) {
                plugin.economy().refund(order.owner(), refund);
                plugin.economy().log(order.owner(), "REMBOURSEMENT", refund, "Annulation commande #" + order.id());
            }
            plugin.msg().send(player, "orders.cancelled", "refund", Text.money(refund));
            return true;
        }
    }

    // ---------------------------------------------------------------- creation

    public void create(Player player, Material material, int amount, long unitPrice) {
        synchronized (lock) {
            int min = plugin.cfg().main().integer("orders.min-amount", 1);
            int max = plugin.cfg().main().integer("orders.max-amount", 2304);
            long minPrice = plugin.cfg().main().money("orders.min-price", "100");
            int maxOpen = plugin.cfg().main().integer("orders.max-open-per-player", 10);

            if (amount < min) {
                plugin.msg().send(player, "orders.min-amount", "amount", min);
                return;
            }
            if (amount > max) {
                plugin.msg().send(player, "orders.max-amount", "amount", max);
                return;
            }
            if (unitPrice < Math.max(1L, minPrice)) {
                plugin.msg().send(player, "orders.min-price", "price", Text.money(Math.max(1L, minPrice)));
                return;
            }
            if (plugin.marketDao().ordersByOwner(player.getUniqueId()).size() >= maxOpen) {
                plugin.msg().send(player, "orders.max-open", "limit", maxOpen);
                return;
            }
            long total;
            try {
                total = Math.multiplyExact(unitPrice, (long) amount);
            } catch (ArithmeticException e) {
                plugin.msg().send(player, "economy.invalid-amount");
                return;
            }
            if (!plugin.economy().has(player.getUniqueId(), total)) {
                plugin.msg().send(player, "orders.not-enough");
                Fx.error(player);
                return;
            }
            if (!plugin.economy().withdraw(player.getUniqueId(), total)) {
                plugin.msg().send(player, "orders.not-enough");
                Fx.error(player);
                return;
            }
            try {
                long id = plugin.marketDao().createOrder(player.getUniqueId(), player.getName(), material, amount, unitPrice);
                plugin.msg().send(player, "orders.created",
                        "amount", amount,
                        "item", Text.niceMaterial(material.name()),
                        "price", Text.money(unitPrice),
                        "total", Text.money(total));
                plugin.economy().log(player.getUniqueId(), "COMMANDE", -total, "Creation commande #" + id);
                Fx.success(player);
            } catch (RuntimeException e) {
                plugin.economy().refund(player.getUniqueId(), total);
                plugin.msg().send(player, "general.database-error");
                Fx.error(player);
            }
        }
    }
}
