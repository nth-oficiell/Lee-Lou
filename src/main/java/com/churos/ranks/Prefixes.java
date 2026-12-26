package com.churos.ranks;

import com.churos.ChurosSMP;
import com.churos.core.Text;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Prefixes joueurs, independants de LuckPerms : stockage SQL + cache memoire. */
public final class Prefixes {

    public static final int MAX_VISIBLE = 24;

    private final PrefixDao dao;
    private final Map<UUID, String> cache = new ConcurrentHashMap<>();
    private java.util.function.Function<UUID, String> fallback;

    public Prefixes(ChurosSMP plugin) {
        this.dao = new PrefixDao(plugin.db());
    }

    /** Prefixe de secours (prefixe du role) quand aucun prefixe personnel n'existe. */
    public void fallback(java.util.function.Function<UUID, String> fallback) {
        this.fallback = fallback;
    }

    /** Prefixe brut, codes couleur & compris ; chaine vide si aucun. */
    public String raw(UUID uuid) {
        String value = cache.computeIfAbsent(uuid, id -> {
            String stored = dao.get(id);
            return stored == null ? "" : stored;
        });
        if (!value.isEmpty()) {
            return value;
        }
        if (fallback != null) {
            String fromRole = fallback.apply(uuid);
            return fromRole == null ? "" : fromRole;
        }
        return "";
    }

    /** Prefixe pret a etre affiche, ou chaine vide. */
    public String colored(UUID uuid) {
        String value = raw(uuid);
        return value.isEmpty() ? "" : Text.color(value);
    }

    public void set(UUID uuid, String prefix) {
        dao.set(uuid, prefix);
        cache.put(uuid, prefix);
    }

    public void reset(UUID uuid) {
        dao.clear(uuid);
        cache.remove(uuid);
    }

    public int size() {
        return cache.size();
    }

    /** Nettoie les retours a la ligne et les caracteres de controle. */
    public static String clean(String input) {
        if (input == null) {
            return "";
        }
        return input.replace('\n', ' ').replace('\r', ' ').replace('\t', ' ').trim();
    }

    /** Nombre de caracteres reellement affiches (codes couleur exclus). */
    public static int visibleLength(String raw) {
        return Text.plain(raw).length();
    }
}
