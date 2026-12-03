package com.nthcore.ranks;

import com.nthcore.NTHCore;
import com.nthcore.core.Text;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Prefixes joueurs, independants de LuckPerms : stockage SQL + cache memoire. */
public final class Prefixes {

    public static final int MAX_VISIBLE = 24;

    private final PrefixDao dao;
    private final Map<UUID, String> cache = new ConcurrentHashMap<>();

    public Prefixes(NTHCore plugin) {
        this.dao = new PrefixDao(plugin.db());
    }

    /** Prefixe brut, codes couleur & compris ; chaine vide si aucun. */
    public String raw(UUID uuid) {
        return cache.computeIfAbsent(uuid, id -> {
            String value = dao.get(id);
            return value == null ? "" : value;
        });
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
