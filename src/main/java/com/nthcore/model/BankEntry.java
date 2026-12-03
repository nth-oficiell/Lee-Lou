package com.nthcore.model;

/** Ligne d'historique bancaire. */
public record BankEntry(String type, long amount, String detail, long created) {
}
