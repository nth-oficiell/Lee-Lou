package com.nthcore.storage;

import com.nthcore.model.Listing;
import com.nthcore.model.MarketHistory;
import com.nthcore.model.MarketOrder;
import org.bukkit.Material;

import java.util.List;
import java.util.UUID;

/** Acces SQL aux commandes d'achat et a l'hotel des ventes. */
public final class MarketDao {

    private final Database db;

    public MarketDao(Database db) {
        this.db = db;
    }

    // ---------------------------------------------------------------- orders

    private MarketOrder mapOrder(java.sql.ResultSet rs) throws java.sql.SQLException {
        Material material = Material.matchMaterial(rs.getString("material"));
        if (material == null) {
            return null;
        }
        UUID owner;
        try {
            owner = UUID.fromString(rs.getString("owner"));
        } catch (IllegalArgumentException e) {
            return null;
        }
        return new MarketOrder(rs.getLong("id"), owner, rs.getString("owner_name"), material,
                rs.getInt("amount"), rs.getInt("remaining"), rs.getLong("unit_price"), rs.getLong("created"));
    }

    public long createOrder(UUID owner, String ownerName, Material material, int amount, long unitPrice) {
        return db.insert("INSERT INTO orders (owner, owner_name, material, amount, remaining, unit_price, created) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?)",
                owner.toString(), ownerName, material.name(), amount, amount, unitPrice, System.currentTimeMillis());
    }

    public MarketOrder order(long id) {
        return db.queryOne("SELECT * FROM orders WHERE id = ?", this::mapOrder, id);
    }

    public List<MarketOrder> openOrders(int limit, int offset) {
        return db.query("SELECT * FROM orders WHERE remaining > 0 ORDER BY unit_price DESC, created ASC LIMIT ? OFFSET ?",
                this::mapOrder, limit, offset);
    }

    public List<MarketOrder> openOrdersByMaterial(Material material) {
        return db.query("SELECT * FROM orders WHERE remaining > 0 AND material = ? ORDER BY unit_price DESC, created ASC",
                this::mapOrder, material.name());
    }

    public List<MarketOrder> ordersByOwner(UUID owner) {
        return db.query("SELECT * FROM orders WHERE owner = ? AND remaining > 0 ORDER BY created DESC",
                this::mapOrder, owner.toString());
    }

    public List<MarketOrder> allOrdersByOwner(UUID owner) {
        return db.query("SELECT * FROM orders WHERE owner = ? ORDER BY created DESC", this::mapOrder, owner.toString());
    }

    public int countOpenOrders() {
        return (int) db.count("SELECT COUNT(*) FROM orders WHERE remaining > 0");
    }

    public void setRemaining(long id, int remaining) {
        db.update("UPDATE orders SET remaining = ? WHERE id = ?", Math.max(0, remaining), id);
    }

    public void deleteOrder(long id) {
        db.update("DELETE FROM order_history WHERE order_id = ?", id);
        db.update("DELETE FROM orders WHERE id = ?", id);
    }

    public void logFill(long orderId, UUID buyer, String buyerName, int amount, long total) {
        db.update("INSERT INTO order_history (order_id, buyer, buyer_name, amount, total, created) VALUES (?, ?, ?, ?, ?, ?)",
                orderId, buyer.toString(), buyerName, amount, total, System.currentTimeMillis());
    }

    public List<MarketHistory> orderHistory(UUID player, int limit) {
        return db.query("SELECT h.id, h.amount, h.total, h.created, o.material, "
                        + "CASE WHEN h.buyer = ? THEN o.owner_name ELSE h.buyer_name END AS other "
                        + "FROM order_history h JOIN orders o ON o.id = h.order_id "
                        + "WHERE h.buyer = ? OR o.owner = ? ORDER BY h.created DESC LIMIT ?",
                rs -> new MarketHistory(rs.getLong("id"), rs.getString("material"), rs.getInt("amount"),
                        rs.getLong("total"), rs.getLong("created"), rs.getString("other")),
                player.toString(), player.toString(), player.toString(), limit);
    }

    // ------------------------------------------------------------- livraisons

    public record PendingDelivery(Material material, int amount) {
    }

    /** Ajoute des objets a la boite de livraison d'un joueur (commandes remplies hors ligne). */
    public void addDelivery(UUID owner, Material material, int amount) {
        if (amount <= 0) {
            return;
        }
        int updated = db.update("UPDATE deliveries SET amount = amount + ? WHERE uuid = ? AND material = ?",
                amount, owner.toString(), material.name());
        if (updated == 0) {
            db.update("INSERT INTO deliveries (uuid, material, amount) VALUES (?, ?, ?)",
                    owner.toString(), material.name(), amount);
        }
    }

    public List<PendingDelivery> deliveries(UUID owner) {
        return db.query("SELECT material, amount FROM deliveries WHERE uuid = ? AND amount > 0",
                rs -> {
                    Material material = Material.matchMaterial(rs.getString("material"));
                    return material == null ? null : new PendingDelivery(material, rs.getInt("amount"));
                }, owner.toString());
    }

    public void setDelivery(UUID owner, Material material, int amount) {
        if (amount <= 0) {
            db.update("DELETE FROM deliveries WHERE uuid = ? AND material = ?", owner.toString(), material.name());
        } else {
            db.update("UPDATE deliveries SET amount = ? WHERE uuid = ? AND material = ?",
                    amount, owner.toString(), material.name());
        }
    }

    // ------------------------------------------------------------------- hui

    private Listing mapListing(java.sql.ResultSet rs) throws java.sql.SQLException {
        UUID seller;
        try {
            seller = UUID.fromString(rs.getString("seller"));
        } catch (IllegalArgumentException e) {
            return null;
        }
        String encoded = rs.getString("item");
        byte[] data;
        try {
            data = java.util.Base64.getDecoder().decode(encoded);
        } catch (IllegalArgumentException e) {
            return null;
        }
        return new Listing(rs.getLong("id"), seller, rs.getString("seller_name"), data, rs.getLong("price"),
                rs.getLong("created"), rs.getLong("expires"), rs.getInt("sold") == 1);
    }

    public long createListing(UUID seller, String sellerName, byte[] itemData, long price, long expiresAt) {
        return db.insert("INSERT INTO ah (seller, seller_name, item, price, created, expires, sold) VALUES (?, ?, ?, ?, ?, ?, 0)",
                seller.toString(), sellerName, java.util.Base64.getEncoder().encodeToString(itemData), price,
                System.currentTimeMillis(), expiresAt);
    }

    public Listing listing(long id) {
        return db.queryOne("SELECT * FROM ah WHERE id = ?", this::mapListing, id);
    }

    public List<Listing> activeListings(int limit, int offset) {
        return db.query("SELECT * FROM ah WHERE sold = 0 AND expires > ? ORDER BY created DESC LIMIT ? OFFSET ?",
                this::mapListing, System.currentTimeMillis(), limit, offset);
    }

    public List<Listing> activeListingsByMaterial(String like, int limit, int offset) {
        return db.query("SELECT * FROM ah WHERE sold = 0 AND expires > ? AND LOWER(seller_name) <> '' "
                        + "ORDER BY price ASC LIMIT ? OFFSET ?",
                this::mapListing, System.currentTimeMillis(), limit, offset);
    }

    public List<Listing> allActiveListings() {
        return db.query("SELECT * FROM ah WHERE sold = 0 AND expires > ? ORDER BY created DESC",
                this::mapListing, System.currentTimeMillis());
    }

    public int countActiveListings() {
        return (int) db.count("SELECT COUNT(*) FROM ah WHERE sold = 0 AND expires > ?", System.currentTimeMillis());
    }

    public List<Listing> listingsBySeller(UUID seller) {
        return db.query("SELECT * FROM ah WHERE seller = ? AND sold = 0 ORDER BY created DESC",
                this::mapListing, seller.toString());
    }

    public List<Listing> expiredListings() {
        return db.query("SELECT * FROM ah WHERE sold = 0 AND expires <= ?", this::mapListing, System.currentTimeMillis());
    }

    public void markSold(long id, UUID buyer) {
        db.update("UPDATE ah SET sold = 1, buyer = ? WHERE id = ? AND sold = 0", buyer.toString(), id);
    }

    public void deleteListing(long id) {
        db.update("DELETE FROM ah WHERE id = ?", id);
    }

    public void logSale(long listingId, UUID seller, UUID buyer, String material, long price) {
        db.update("INSERT INTO ah_history (listing_id, seller, buyer, material, price, created) VALUES (?, ?, ?, ?, ?, ?)",
                listingId, seller == null ? null : seller.toString(), buyer == null ? null : buyer.toString(),
                material, price, System.currentTimeMillis());
    }

    public List<MarketHistory> ahHistory(UUID player, int limit) {
        return db.query("SELECT id, material, price, created, buyer FROM ah_history WHERE seller = ? OR buyer = ? "
                        + "ORDER BY created DESC LIMIT ?",
                rs -> new MarketHistory(rs.getLong("id"), rs.getString("material"), 1, rs.getLong("price"),
                        rs.getLong("created"), rs.getString("buyer")),
                player.toString(), player.toString(), limit);
    }
}
