package com.nthcore.model;

/** Ligne d'historique d'une transaction (orders ou hotel des ventes). */
public record MarketHistory(long id, String material, int amount, long total, long created, String other) {
}
