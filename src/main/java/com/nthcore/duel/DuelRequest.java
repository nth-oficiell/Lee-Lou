package com.nthcore.duel;

import java.util.UUID;

/** Demande de duel en attente, avec expiration. */
record DuelRequest(UUID challenger, String name, long expiresAt) {

    boolean expired(long now) {
        return now >= expiresAt;
    }
}
