package com.nthcore.auction;

import com.nthcore.NTHCore;
import com.nthcore.auction.command.AuctionCommand;
import com.nthcore.auction.gui.AuctionGui;
import com.nthcore.auction.gui.AuctionHistoryGui;
import com.nthcore.auction.gui.OwnListingsGui;
import com.nthcore.core.Fx;
import com.nthcore.core.Items;
import com.nthcore.core.Module;
import com.nthcore.core.Text;
import com.nthcore.model.Listing;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Hotel des ventes : mise en vente, achat, annulation et restitution des
 * objets expires. Les objets sont serialises en base : aucune perte possible.
 * Toutes les mutations d'une annonce passent par un verrou unique et par une
 * relecture de l'etat avant paiement.
 */
public final class AuctionModule implements Module, Listener {

    private final NTHCore plugin;
    private final Object lock = new Object();
    private BukkitTask expiryTask;

    public AuctionModule(NTHCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public String id() {
        return "auction";
    }

    @Override
    public void enable() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
        plugin.command("ah", new AuctionCommand(plugin, this));
        expiryTask = Bukkit.getScheduler().runTaskTimer(plugin, this::deliverExpiredOnline, 20L * 60L, 20L * 300L);
    }

    @Override
    public void disable() {
        if (expiryTask != null) {
            expiryTask.cancel();
        }
    }

    @Override
    public String status() {
        return "annonces actives : " + plugin.marketDao().countActiveListings();
    }

    // ------------------------------------------------------------------ acces

    public void open(Player player) {
        new AuctionGui(plugin, player, this, null).open();
    }

    public void openSearch(Player player, String query) {
        new AuctionGui(plugin, player, this, query).open();
    }

    public void openOwn(Player player) {
        new OwnListingsGui(plugin, player, this).open();
    }

    public void openHistory(Player player) {
        new AuctionHistoryGui(plugin, player).open();
    }

    public List<Listing> browse() {
        return plugin.marketDao().allActiveListings();
    }

    public List<Listing> ownListings(Player player) {
        return plugin.marketDao().listingsBySeller(player.getUniqueId());
    }

    public List<Listing> search(String query) {
        String needle = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        List<Listing> out = new ArrayList<>();
        for (Listing listing : browse()) {
            ItemStack item = itemOf(listing);
            if (item == null) {
                continue;
            }
            String material = item.getType().name().toLowerCase(Locale.ROOT);
            String pretty = Text.niceMaterial(item.getType().name()).toLowerCase(Locale.ROOT);
            String display = Items.displayName(item).toLowerCase(Locale.ROOT);
            if (needle.isEmpty() || material.contains(needle) || pretty.contains(needle) || display.contains(needle)) {
                out.add(listing);
            }
        }
        return out;
    }

    /** Decode l'item stocke, ou null si l'annonce est illisible. */
    public ItemStack itemOf(Listing listing) {
        if (listing == null || listing.itemData() == null || listing.itemData().length == 0) {
            return null;
        }
        try {
            ItemStack[] items = ItemStack.deserializeItemsFromBytes(listing.itemData());
            if (items.length == 0 || items[0] == null) {
                return null;
            }
            return items[0];
        } catch (RuntimeException e) {
            return null;
        }
    }

    // ---------------------------------------------------------------- creation

    public void createFromHand(Player player, long price, int days) {
        if (!player.hasPermission("nthcore.ah.sell")) {
            plugin.msg().send(player, "general.no-permission");
            return;
        }
        synchronized (lock) {
            ItemStack hand = player.getInventory().getItemInMainHand();
            if (hand == null || hand.getType().isAir() || hand.getAmount() <= 0 || Items.isMenuItem(hand)) {
                plugin.msg().send(player, "ah.no-item");
                Fx.error(player);
                return;
            }
            long minPrice = plugin.cfg().main().money("ah.min-price", "1000");
            long maxPrice = plugin.cfg().main().money("ah.max-price", "100000000");
            if (price < Math.max(1L, minPrice)) {
                plugin.msg().sendRaw(player, plugin.msg().prefix() + "&cPrix minimum : &f" + Text.money(Math.max(1L, minPrice)));
                return;
            }
            if (price > maxPrice) {
                plugin.msg().sendRaw(player, plugin.msg().prefix() + "&cPrix maximum : &f" + Text.money(maxPrice));
                return;
            }
            List<Integer> allowed = plugin.cfg().main().raw().getIntegerList("ah.durations");
            if (allowed.isEmpty()) {
                allowed = List.of(1, 3, 7);
            }
            if (!allowed.contains(days)) {
                plugin.msg().sendRaw(player, plugin.msg().prefix() + "&cDurée invalide. Valeurs : &f" + allowed);
                return;
            }
            int max = maxListings(player);
            int current = plugin.marketDao().listingsBySeller(player.getUniqueId()).stream()
                    .filter(listing -> !listing.expired())
                    .toList().size();
            if (max >= 0 && current >= max) {
                plugin.msg().send(player, "ah.max-listings", "limit", max);
                Fx.error(player);
                return;
            }
            ItemStack sold = hand.clone();
            byte[] data;
            try {
                data = ItemStack.serializeItemsAsBytes(new ItemStack[]{sold});
            } catch (RuntimeException e) {
                plugin.msg().sendRaw(player, plugin.msg().prefix() + "&cCet objet ne peut pas etre mis en vente.");
                return;
            }
            long expires = System.currentTimeMillis() + days * 86_400_000L;
            try {
                plugin.marketDao().createListing(player.getUniqueId(), player.getName(), data, price, expires);
            } catch (RuntimeException e) {
                plugin.msg().send(player, "general.database-error");
                Fx.error(player);
                return;
            }
            player.getInventory().setItemInMainHand(null);
            plugin.msg().send(player, "ah.listed",
                    "price", Text.money(price),
                    "duration", Text.duration(days * 86_400_000L));
            Fx.success(player);
        }
    }

    // ------------------------------------------------------------------- achat

    public boolean buy(Player buyer, long listingId) {
        synchronized (lock) {
            Listing listing = plugin.marketDao().listing(listingId);
            if (listing == null || listing.sold()) {
                plugin.msg().send(buyer, "ah.expired");
                return false;
            }
            if (listing.expired()) {
                plugin.msg().send(buyer, "ah.expired");
                return false;
            }
            if (listing.seller().equals(buyer.getUniqueId())) {
                plugin.msg().send(buyer, "ah.own-listing");
                return false;
            }
            ItemStack item = itemOf(listing);
            if (item == null) {
                plugin.msg().sendRaw(buyer, plugin.msg().prefix() + "&cCette annonce est illisible, contacte un staff.");
                return false;
            }
            if (!plugin.economy().has(buyer.getUniqueId(), listing.price())) {
                plugin.msg().send(buyer, "ah.no-money");
                Fx.error(buyer);
                return false;
            }
            if (!Items.hasSpace(buyer, item, item.getAmount())) {
                plugin.msg().send(buyer, "general.inventory-full");
                Fx.error(buyer);
                return false;
            }
            if (!plugin.economy().withdraw(buyer.getUniqueId(), listing.price())) {
                plugin.msg().send(buyer, "ah.no-money");
                return false;
            }
            int marked = 0;
            try {
                marked = plugin.marketDao().markSold(listing.id(), buyer.getUniqueId());
                Listing after = marked > 0 ? plugin.marketDao().listing(listing.id()) : null;
                if (marked == 0 || after == null || !after.sold()) {
                    plugin.economy().refund(buyer.getUniqueId(), listing.price());
                    plugin.msg().send(buyer, "ah.expired");
                    return false;
                }
                plugin.marketDao().logSale(listing.id(), listing.seller(), buyer.getUniqueId(),
                        item.getType().name(), listing.price());
            } catch (RuntimeException e) {
                if (marked > 0) {
                    try {
                        plugin.marketDao().unmarkSold(listing.id());
                    } catch (RuntimeException ignored) {
                        // L'annonce reste vendue : on ne peut pas faire mieux ici.
                    }
                }
                plugin.economy().refund(buyer.getUniqueId(), listing.price());
                plugin.msg().send(buyer, "general.database-error");
                Fx.error(buyer);
                return false;
            }
            double taxPercent = plugin.cfg().main().dec("ah.tax-percent", 5D);
            long tax = plugin.economy().taxPercent(listing.price(), taxPercent);
            long net = Math.max(0L, listing.price() - tax);
            plugin.economy().deposit(listing.seller(), net);
            plugin.economy().log(listing.seller(), "AH", net, "Vente #" + listing.id());
            if (tax > 0) {
                plugin.economy().log(listing.seller(), "TAXE", -tax, "Taxe hotel des ventes #" + listing.id());
            }

            Items.give(buyer, item);
            plugin.msg().send(buyer, "ah.bought",
                    "item", Text.niceMaterial(item.getType().name()) + " x" + item.getAmount(),
                    "price", Text.money(listing.price()));
            Fx.money(buyer);
            Player seller = Bukkit.getPlayer(listing.seller());
            if (seller != null && plugin.cfg().main().bool("ah.notify-seller", true)) {
                plugin.msg().sendRaw(seller, plugin.msg().prefix() + "&aTon annonce &f"
                        + Text.niceMaterial(item.getType().name()) + " &aa ete vendue pour &e"
                        + Text.money(net) + "&a.");
                Fx.money(seller);
            }
            return true;
        }
    }

    // --------------------------------------------------------------- annulation

    public boolean cancel(Player player, long listingId) {
        synchronized (lock) {
            Listing listing = plugin.marketDao().listing(listingId);
            if (listing == null || listing.sold()) {
                plugin.msg().send(player, "ah.expired");
                return false;
            }
            boolean staff = player.hasPermission("nthcore.ah.admin");
            if (!listing.seller().equals(player.getUniqueId()) && !staff) {
                plugin.msg().send(player, "general.no-permission");
                return false;
            }
            ItemStack item = itemOf(listing);
            if (item == null) {
                plugin.msg().sendRaw(player, plugin.msg().prefix() + "&cAnnonce illisible : signale-la au staff.");
                return false;
            }
            if (!Items.hasSpace(player, item, item.getAmount())) {
                plugin.msg().send(player, "general.inventory-full");
                Fx.error(player);
                return false;
            }
            int deleted;
            try {
                deleted = plugin.marketDao().deleteListing(listing.id());
            } catch (RuntimeException e) {
                plugin.msg().send(player, "general.database-error");
                Fx.error(player);
                return false;
            }
            if (deleted == 0) {
                plugin.msg().send(player, "ah.expired");
                return false;
            }
            Items.give(player, item);
            plugin.msg().send(player, "ah.cancelled");
            Fx.success(player);
            return true;
        }
    }

    /** Recoit une annonce expirée (ou annulée) et rend l'objet. */
    public boolean collect(Player player, long listingId) {
        synchronized (lock) {
            Listing listing = plugin.marketDao().listing(listingId);
            if (listing == null || listing.sold()) {
                plugin.msg().send(player, "ah.expired");
                return false;
            }
            if (!listing.seller().equals(player.getUniqueId()) && !player.hasPermission("nthcore.ah.admin")) {
                plugin.msg().send(player, "general.no-permission");
                return false;
            }
            ItemStack item = itemOf(listing);
            if (item == null) {
                plugin.msg().sendRaw(player, plugin.msg().prefix() + "&cAnnonce illisible : signale-la au staff.");
                return false;
            }
            if (!Items.hasSpace(player, item, item.getAmount())) {
                plugin.msg().send(player, "general.inventory-full");
                Fx.error(player);
                return false;
            }
            int deleted;
            try {
                deleted = plugin.marketDao().deleteListing(listing.id());
            } catch (RuntimeException e) {
                plugin.msg().send(player, "general.database-error");
                Fx.error(player);
                return false;
            }
            if (deleted == 0) {
                plugin.msg().send(player, "ah.expired");
                return false;
            }
            Items.give(player, item);
            plugin.msg().send(player, "ah.expired-return",
                    "item", Text.niceMaterial(item.getType().name()) + " x" + item.getAmount());
            Fx.money(player);
            return true;
        }
    }

    public void deliverExpired(Player player) {
        int count = 0;
        synchronized (lock) {
            for (Listing listing : plugin.marketDao().expiredListings()) {
                if (!listing.seller().equals(player.getUniqueId())) {
                    continue;
                }
                ItemStack item = itemOf(listing);
                if (item == null) {
                    continue;
                }
                if (!Items.hasSpace(player, item, item.getAmount())) {
                    continue;
                }
                int deleted;
                try {
                    deleted = plugin.marketDao().deleteListing(listing.id());
                } catch (RuntimeException e) {
                    continue;
                }
                if (deleted == 0) {
                    continue;
                }
                Items.give(player, item);
                count++;
            }
        }
        if (count > 0) {
            plugin.msg().send(player, "ah.expired-return", "item", count + " annonce(s)");
        }
    }

    private void deliverExpiredOnline() {
        for (Player online : Bukkit.getOnlinePlayers()) {
            deliverExpired(online);
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        plugin.later(() -> {
            if (player.isOnline()) {
                deliverExpired(player);
            }
        }, 40L);
    }

    /** Limite d'annonces actives : config globale + surcharges par role (-1 = illimite). */
    public int maxListings(Player player) {
        int fallback = plugin.cfg().main().integer("ah.max-listings-per-player", 10);
        com.nthcore.roles.RolesModule roles = plugin.modules() == null ? null
                : plugin.modules().get("roles", com.nthcore.roles.RolesModule.class);
        if (roles == null) {
            return fallback;
        }
        int best = fallback;
        for (String role : roles.effectiveRoles(player.getUniqueId())) {
            String path = "ah.role-limits." + role;
            if (!plugin.cfg().main().has(path)) {
                continue;
            }
            int value = plugin.cfg().main().integer(path, fallback);
            if (value < 0) {
                return -1;
            }
            best = Math.max(best, value);
        }
        return best;
    }

    public long defaultDurationDays() {
        List<Integer> allowed = plugin.cfg().main().raw().getIntegerList("ah.durations");
        int fallback = plugin.cfg().main().integer("ah.default-duration-days", 3);
        return allowed.contains(fallback) ? fallback : (allowed.isEmpty() ? 3 : allowed.get(0));
    }

    public List<Integer> durations() {
        List<Integer> allowed = plugin.cfg().main().raw().getIntegerList("ah.durations");
        return allowed.isEmpty() ? List.of(1, 3, 7) : allowed;
    }

    /** Utilitaire pour les menus : icone d'apercu d'une annonce. */
    public Material previewMaterial(Listing listing) {
        ItemStack item = itemOf(listing);
        return item == null ? Material.BARRIER : item.getType();
    }
}
