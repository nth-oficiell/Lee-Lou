package com.nthcore.duel;

import java.util.UUID;

/** Demande de duel en attente, avec expiration et mise optionnelle en centimes. */
record DuelRequest(UUID challenger, String name, long expiresAt, long wager) {

    boolean expired(long now) {
        return now >= expiresAt;
    }
}
