package com.nthcore.model;

import com.nthcore.core.Text;

import java.util.UUID;

/** Une sanction enregistree. */
public record Sanction(long id, UUID target, String targetName, SanctionType type, String reason,
                       String staff, long created, Long expiresAt, boolean active, String ip) {

    public boolean expired() {
        return expiresAt != null && expiresAt <= System.currentTimeMillis();
    }

    public boolean currentlyActive() {
        return active && !expired();
    }

    public String durationLabel() {
        if (expiresAt == null) {
            return "permanent";
        }
        return Text.duration(Math.max(0L, expiresAt - created));
    }

    public String remainingLabel() {
        if (expiresAt == null) {
            return "permanent";
        }
        return Text.timeUntil(expiresAt);
    }

    public enum SanctionType {
        BAN, MUTE, IPBAN, KICK, FREEZE, WARN
    }
}
