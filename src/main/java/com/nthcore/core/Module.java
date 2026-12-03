package com.nthcore.core;

import com.nthcore.NTHCore;

/**
 * Un module independant de NTHCore. Chaque module est active et desactive
 * proprement, et peut etre recharge a chaud sans redemarrer le serveur.
 */
public interface Module {

    /** Identifiant unique, en minuscules (ex: "economy"). */
    String id();

    /** Appele a l'activation du plugin. */
    void enable();

    /** Appele a la desactivation du plugin. */
    void disable();

    /** Appele sur /nthcore reload. */
    default void reload() {
    }

    /** Nombre de listeners/commandes enregistres, pour les logs. */
    default String status() {
        return "actif";
    }

    default NTHCore plugin() {
        return NTHCore.get();
    }
}
