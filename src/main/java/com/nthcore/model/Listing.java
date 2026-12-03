package com.nthcore.model;

import com.nthcore.core.Text;

import java.util.UUID;

/** Objet mis en vente a l'hotel des ventes. */
public record Listing(long id, UUID seller, String sellerName, byte[] itemData, long price,
                      long created, long expiresAt, boolean sold) {

    public boolean expired() {
        return expiresAt <= System.currentTimeMillis();
    }

    public String remainingLabel() {
        return Text.timeUntil(expiresAt);
    }
}
